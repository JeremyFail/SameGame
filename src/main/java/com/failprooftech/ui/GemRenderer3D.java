package com.failprooftech.ui;

import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GLAutoDrawable;
import com.jogamp.opengl.GLCapabilities;
import com.jogamp.opengl.GLContext;
import com.jogamp.opengl.GLDrawableFactory;
import com.jogamp.opengl.GLProfile;
import com.jogamp.opengl.util.awt.AWTGLReadBufferUtil;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.FloatBuffer;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * OpenGL offscreen renderer for faceted 3D gems.
 * <p>
 * All JOGL work runs on a dedicated background thread so OpenGL never initializes
 * on the Swing event dispatch thread (which breaks menus and painting on Windows).
 * </p>
 */
final class GemRenderer3D
{

    private static final Object INIT_LOCK = new Object();
    private static volatile Boolean available;
    private static volatile boolean initAttempted;
    private static GLAutoDrawable drawable;
    private static GLContext glContext;
    private static int drawableSize;
    private static ExecutorService glThread;
    private static AWTGLReadBufferUtil readBufferUtil;

    /** Rest-pose images keyed by size, color index, and RGB. */
    private static final Map<Long, BufferedImage> STATIC_CACHE = new LinkedHashMap<>(64, 0.75f, true)
    {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, BufferedImage> eldest)
        {
            return size() > 48;
        }
    };

    /** Spinning images keyed by rest key plus quantized angle. */
    private static final Map<Long, BufferedImage> SPIN_CACHE = new LinkedHashMap<>(128, 0.75f, true)
    {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, BufferedImage> eldest)
        {
            return size() > 96;
        }
    };

    private static final int MAX_DRAWABLE_SIZE = 384;

    private GemRenderer3D()
    {
    }

    /**
     * Probes OpenGL on the dedicated render thread during startup.
     *
     * @return {@code true} when initialization and a test render succeed
     */
    static Boolean probeAtStartup()
    {
        return runOnGlThread(() ->
        {
            GemMesh.clearCache();
            if (!Boolean.TRUE.equals(ensureInitializedOnGlThread()))
            {
                OpenGLGemCapability.markUnavailable("Could not create an OpenGL context.");
                return false;
            }
            BufferedImage test = renderOnGlThread(56, Color.BLUE, 0, 20f);
            if (test == null || !hasVisibleGemPixels(test))
            {
                available = false;
                OpenGLGemCapability.markUnavailable("OpenGL test render produced no visible gem output.");
                return false;
            }
            return true;
        }, 20);
    }

    /**
     * Draws a 3D gem via offscreen OpenGL, falling back to 2D on failure.
     *
     * @param g2           target graphics context
     * @param x            tile left edge in pixels
     * @param y            tile top edge in pixels
     * @param size         tile width and height in pixels
     * @param base         gem base color
     * @param colorIndex   palette index (selects mesh shape)
     * @param highlighted  whether to draw a selection overlay
     * @param spinDegrees  Y-axis spin angle
     */
    static void draw(Graphics2D g2, int x, int y, int size, Color base,
                     int colorIndex, boolean highlighted, float spinDegrees)
    {
        BufferedImage image = lookupCachedImage(size, base, colorIndex, spinDegrees);
        if (image == null)
        {
            image = runOnGlThread(
                    () -> renderOnGlThread(size, base, colorIndex, spinDegrees), 5);
        }
        if (image == null)
        {
            GemRenderer2D.draw(g2, x, y, size, base, colorIndex, highlighted, spinDegrees);
            return;
        }

        g2.drawImage(image, x, y, null);
        if (highlighted)
        {
            g2.setColor(new Color(255, 255, 255, 75));
            g2.fillRoundRect(x + 1, y + 1, size - 2, size - 2, 4, 4);
        }
    }

    /** Returns a cached gem image without submitting to the OpenGL thread. */
    static BufferedImage lookupCachedImage(int size, Color base, int colorIndex, float spinDegrees)
    {
        if (!Boolean.TRUE.equals(available) || size < 4)
        {
            return null;
        }
        int meshIndex = colorIndex % 6;
        int rgb = base.getRGB() & 0xFFFFFF;
        float spinNorm = spinDegrees % 360f;
        if (spinNorm < 0f)
        {
            spinNorm += 360f;
        }
        boolean atRest = spinNorm < 0.5f || spinNorm > 359.5f;
        long restKey = restCacheKey(size, meshIndex, rgb);
        if (atRest)
        {
            return STATIC_CACHE.get(restKey);
        }
        int spinBucket = Math.round(spinNorm) % 360;
        return SPIN_CACHE.get(spinCacheKey(restKey, spinBucket));
    }

    /** Submits work to the dedicated OpenGL thread with a timeout. */
    private static <T> T runOnGlThread(Callable<T> task, int timeoutSeconds)
    {
        ensureGlThread();
        Future<T> future = glThread.submit(task);
        try
        {
            return future.get(timeoutSeconds, TimeUnit.SECONDS);
        }
        catch (TimeoutException ex)
        {
            future.cancel(true);
            System.err.println("Same Game: OpenGL gem rendering timed out");
            available = false;
            return null;
        }
        catch (Exception ex)
        {
            System.err.println("Same Game: OpenGL gem rendering error: " + ex.getMessage());
            available = false;
            return null;
        }
    }

    /** Lazily starts the single-thread OpenGL executor. */
    private static void ensureGlThread()
    {
        if (glThread != null)
        {
            return;
        }
        synchronized (INIT_LOCK)
        {
            if (glThread != null)
            {
                return;
            }
            ThreadFactory factory = runnable ->
            {
                Thread thread = new Thread(runnable, "SameGame-GemOpenGL");
                thread.setDaemon(true);
                return thread;
            };
            glThread = Executors.newSingleThreadExecutor(factory);
        }
    }

    /** Creates the offscreen drawable and GL2 context (once per JVM). */
    private static Boolean ensureInitializedOnGlThread()
    {
        if (initAttempted)
        {
            return available;
        }
        initAttempted = true;
        try
        {
            GLProfile.initSingleton();
            GLProfile profile = GLProfile.get(GLProfile.GL2);
            if (profile == null)
            {
                available = false;
                return false;
            }
            GLCapabilities caps = new GLCapabilities(profile);
            caps.setOnscreen(false);
            caps.setDoubleBuffered(false);
            caps.setAlphaBits(8);
            caps.setDepthBits(24);
            drawableSize = MAX_DRAWABLE_SIZE;
            drawable = GLDrawableFactory.getFactory(profile)
                    .createOffscreenAutoDrawable(null, caps, null, drawableSize, drawableSize);
            if (drawable == null)
            {
                available = false;
                return false;
            }
            GLContext context = drawable.createContext(null);
            if (context == null)
            {
                available = false;
                return false;
            }
            glContext = context;
            if (!drawable.isRealized())
            {
                drawable.setRealized(true);
            }
            if (context.makeCurrent() == 0)
            {
                available = false;
                return false;
            }
            try
            {
                readBufferUtil = new AWTGLReadBufferUtil(profile, false);
                GL2 gl = context.getGL().getGL2();
                gl.glGetError();
            }
            finally
            {
                context.release();
            }
            available = true;
            return true;
        }
        catch (Throwable ex)
        {
            System.err.println("Same Game: OpenGL initialization failed: " + ex.getMessage());
            available = false;
            drawable = null;
            return false;
        }
    }

    /** Renders a gem to a cached ARGB image on the OpenGL thread. */
    private static BufferedImage renderOnGlThread(int size, Color base, int colorIndex, float spinDegrees)
    {
        if (!Boolean.TRUE.equals(available) || drawable == null || glContext == null || size < 4)
        {
            return null;
        }

        int meshIndex = colorIndex % 6;
        int rgb = base.getRGB() & 0xFFFFFF;
        float spinNorm = spinDegrees % 360f;
        if (spinNorm < 0f)
        {
            spinNorm += 360f;
        }
        boolean atRest = spinNorm < 0.5f || spinNorm > 359.5f;
        int spinBucket = atRest ? -1 : Math.round(spinNorm) % 360;

        // Cache lookup
        long restKey = restCacheKey(size, meshIndex, rgb);
        if (atRest)
        {
            BufferedImage cached = STATIC_CACHE.get(restKey);
            if (cached != null)
            {
                return cached;
            }
        }
        else
        {
            long spinKey = spinCacheKey(restKey, spinBucket);
            BufferedImage cached = SPIN_CACHE.get(spinKey);
            if (cached != null)
            {
                return cached;
            }
        }

        try
        {
            GLContext context = glContext;
            if (context.makeCurrent() == 0)
            {
                return null;
            }
            try
            {
                int renderSize = Math.min(size, drawableSize);
                GL2 gl = context.getGL().getGL2();
                gl.glViewport(0, 0, renderSize, renderSize);
                gl.glClearColor(0f, 0f, 0f, 0f);
                gl.glClear(GL.GL_COLOR_BUFFER_BIT | GL.GL_DEPTH_BUFFER_BIT);
                gl.glEnable(GL.GL_DEPTH_TEST);
                gl.glDisable(GL2.GL_CULL_FACE);
                gl.glEnable(GL2.GL_LIGHTING);
                gl.glEnable(GL2.GL_LIGHT0);
                gl.glEnable(GL2.GL_LIGHT1);
                gl.glEnable(GL2.GL_NORMALIZE);
                gl.glShadeModel(GL2.GL_SMOOTH);
                gl.glDisable(GL.GL_BLEND);
                gl.glDisable(GL2.GL_COLOR_MATERIAL);

                // Camera and lights
                gl.glMatrixMode(GL2.GL_PROJECTION);
                gl.glLoadIdentity();
                perspective(gl, 40f, 1f, 0.15f, 8f);
                gl.glMatrixMode(GL2.GL_MODELVIEW);
                gl.glLoadIdentity();
                lookAt(gl, 0f, 0.22f, 2.15f, 0f, 0f, 0f, 0f, 1f, 0f);

                float[] keyLight = {-0.85f, 1.25f, 0.8f, 0f};
                gl.glLightfv(GL2.GL_LIGHT0, GL2.GL_POSITION, keyLight, 0);
                float[] keyAmbient = {0.04f, 0.04f, 0.05f, 1f};
                float[] keyDiffuse = {1f, 1f, 1f, 1f};
                float[] keySpecular = {0.85f, 0.85f, 0.9f, 1f};
                gl.glLightfv(GL2.GL_LIGHT0, GL2.GL_AMBIENT, keyAmbient, 0);
                gl.glLightfv(GL2.GL_LIGHT0, GL2.GL_DIFFUSE, keyDiffuse, 0);
                gl.glLightfv(GL2.GL_LIGHT0, GL2.GL_SPECULAR, keySpecular, 0);

                float[] fillLight = {0.75f, 0.3f, -0.65f, 0f};
                gl.glLightfv(GL2.GL_LIGHT1, GL2.GL_POSITION, fillLight, 0);
                float[] fillAmbient = {0.03f, 0.03f, 0.04f, 1f};
                float[] fillDiffuse = {0.42f, 0.42f, 0.48f, 1f};
                gl.glLightfv(GL2.GL_LIGHT1, GL2.GL_AMBIENT, fillAmbient, 0);
                gl.glLightfv(GL2.GL_LIGHT1, GL2.GL_DIFFUSE, fillDiffuse, 0);

                float[] rimLight = {0.2f, 0.5f, 1.1f, 0f};
                gl.glEnable(GL2.GL_LIGHT2);
                gl.glLightfv(GL2.GL_LIGHT2, GL2.GL_POSITION, rimLight, 0);
                float[] rimDiffuse = {0.22f, 0.22f, 0.28f, 1f};
                gl.glLightfv(GL2.GL_LIGHT2, GL2.GL_DIFFUSE, rimDiffuse, 0);

                float r = base.getRed() / 255f;
                float g = base.getGreen() / 255f;
                float b = base.getBlue() / 255f;
                float[] matAmbient = {r * 0.42f, g * 0.42f, b * 0.42f, 1f};
                float[] matDiffuse = {r, g, b, 1f};
                float[] matSpecular = {0.65f, 0.65f, 0.7f, 1f};
                gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_AMBIENT, matAmbient, 0);
                gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_DIFFUSE, matDiffuse, 0);
                gl.glMaterialfv(GL2.GL_FRONT_AND_BACK, GL2.GL_SPECULAR, matSpecular, 0);
                gl.glMaterialf(GL2.GL_FRONT_AND_BACK, GL2.GL_SHININESS, 90f);

                // Draw faceted mesh
                gl.glColor4f(r, g, b, 1f);
                gl.glRotatef(16f, 1f, 0f, 0f);
                gl.glRotatef(spinDegrees, 0f, 1f, 0f);

                GemMesh mesh = GemMesh.forColorIndex(meshIndex);
                gl.glBegin(GL2.GL_TRIANGLES);
                float[] verts = mesh.vertices();
                float[] norms = mesh.normals();
                for (int i = 0; i < verts.length; i += 9)
                {
                    gl.glNormal3f(norms[i], norms[i + 1], norms[i + 2]);
                    gl.glVertex3f(verts[i], verts[i + 1], verts[i + 2]);
                    gl.glNormal3f(norms[i + 3], norms[i + 4], norms[i + 5]);
                    gl.glVertex3f(verts[i + 3], verts[i + 4], verts[i + 5]);
                    gl.glNormal3f(norms[i + 6], norms[i + 7], norms[i + 8]);
                    gl.glVertex3f(verts[i + 6], verts[i + 7], verts[i + 8]);
                }
                gl.glEnd();
                gl.glFinish();

                // Read pixels and scale to requested size
                BufferedImage rendered = copyImage(readBufferUtil.readPixelsToBufferedImage(
                        gl, 0, 0, renderSize, renderSize, true));

                if (renderSize != size)
                {
                    BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g2 = scaled.createGraphics();
                    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                            RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g2.drawImage(rendered, 0, 0, size, size, null);
                    g2.dispose();
                    rendered = scaled;
                }

                if (atRest && renderSize == size)
                {
                    STATIC_CACHE.put(restKey, rendered);
                }
                else if (!atRest)
                {
                    SPIN_CACHE.put(spinCacheKey(restKey, spinBucket), rendered);
                }

                return rendered;
            }
            finally
            {
                context.release();
            }
        }
        catch (Throwable ex)
        {
            System.err.println("Same Game: OpenGL render failed: " + ex.getMessage());
            available = false;
            return null;
        }
    }

    /** Deep-copies pixel data - JOGL readback buffers may be reused internally. */
    private static BufferedImage copyImage(BufferedImage source)
    {
        if (source == null)
        {
            return null;
        }
        BufferedImage copy = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = copy.createGraphics();
        g2.drawImage(source, 0, 0, null);
        g2.dispose();
        return copy;
    }

    private static long restCacheKey(int size, int meshIndex, int rgb)
    {
        return ((long) size << 32) | ((long) meshIndex << 24) | (rgb & 0xFFFFFFL);
    }

    private static long spinCacheKey(long restKey, int spinBucket)
    {
        return (restKey << 9) | (spinBucket & 0x1FF);
    }

    /** Builds a perspective projection matrix on the current GL stack. */
    private static void perspective(GL2 gl, float fovyDeg, float aspect, float zNear, float zFar)
    {
        float fH = (float) Math.tan(Math.toRadians(fovyDeg / 2f)) * zNear;
        float fW = fH * aspect;
        gl.glFrustumf(-fW, fW, -fH, fH, zNear, zFar);
    }

    /** Applies a look-at transform on the current GL modelview stack. */
    private static void lookAt(GL2 gl, float eyeX, float eyeY, float eyeZ,
                             float centerX, float centerY, float centerZ,
                             float upX, float upY, float upZ)
    {
        float fx = centerX - eyeX;
        float fy = centerY - eyeY;
        float fz = centerZ - eyeZ;
        float rlf = 1f / (float) Math.sqrt(fx * fx + fy * fy + fz * fz);
        fx *= rlf;
        fy *= rlf;
        fz *= rlf;

        float sx = fy * upZ - fz * upY;
        float sy = fz * upX - fx * upZ;
        float sz = fx * upY - fy * upX;
        float rls = 1f / (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
        sx *= rls;
        sy *= rls;
        sz *= rls;

        float ux = sy * fz - sz * fy;
        float uy = sz * fx - sx * fz;
        float uz = sx * fy - sy * fx;

        float[] m = {
                sx, ux, -fx, 0f,
                sy, uy, -fy, 0f,
                sz, uz, -fz, 0f,
                0f, 0f, 0f, 1f
        };
        FloatBuffer matrix = com.jogamp.common.nio.Buffers.newDirectFloatBuffer(m);
        gl.glMultMatrixf(matrix);
        gl.glTranslatef(-eyeX, -eyeY, -eyeZ);
    }

    /** Returns whether a test render contains enough visible gem pixels. */
    private static boolean hasVisibleGemPixels(BufferedImage image)
    {
        int width = image.getWidth();
        int height = image.getHeight();
        int visible = 0;
        for (int y = height / 4; y < height * 3 / 4; y++)
        {
            for (int x = width / 4; x < width * 3 / 4; x++)
            {
                int argb = image.getRGB(x, y);
                int a = (argb >> 24) & 0xFF;
                int r = (argb >> 16) & 0xFF;
                int g = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                if (a > 20 && (r + g + b) > 60)
                {
                    visible++;
                    if (visible > 40)
                    {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
