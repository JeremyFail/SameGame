package com.failprooftech.ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Faceted 3D gem meshes with Bejeweled-style crown/pavilion detail.
 * <p>
 * Gems are built in the X-Y plane (camera looks down +Z) with shallow Z depth
 * so silhouettes match the 2D renderer at rest and spin naturally on Y.
 * </p>
 */
final class GemMesh
{

    private final float[] vertices;
    private final float[] normals;

    private static final GemMesh[] CACHE = new GemMesh[6];

    private GemMesh(float[] vertices, float[] normals)
    {
        this.vertices = vertices;
        this.normals = normals;
    }

    /**
     * Clears cached mesh geometry (called when OpenGL is re-probed).
     */
    static void clearCache()
    {
        for (int i = 0; i < CACHE.length; i++)
        {
            CACHE[i] = null;
        }
    }

    /**
     * Returns the shared mesh for a palette index (0–5).
     *
     * @param colorIndex palette index
     * @return cached {@link GemMesh} for that shape
     */
    static GemMesh forColorIndex(int colorIndex)
    {
        int index = colorIndex % 6;
        if (CACHE[index] == null)
        {
            CACHE[index] = switch (index)
            {
                case 0 -> buildShield();
                case 1 -> buildSquare();
                case 2 -> buildTriangle();
                case 3 -> buildRhombusDiamond();
                case 4 -> buildFacetedSphere();
                default -> buildFrontHex();
            };
        }
        return CACHE[index];
    }

    /**
     * Interleaved triangle vertices ({@code x,y,z} triplets).
     *
     * @return interleaved triangle vertices
     */
    float[] vertices()
    {
        return vertices;
    }

    /**
     * Per-vertex normals matching {@link #vertices()}.
     *
     * @return per-vertex normals
     */
    float[] normals()
    {
        return normals;
    }

    /**
     * Builds a shield mesh.
     *
     * @return shield mesh
     */
    private static GemMesh buildShield()
    {
        MeshBuilder m = new MeshBuilder();
        m.addShieldBejeweled();
        return m.build();
    }

    /**
     * Builds a square mesh.
     *
     * @return square mesh
     */
    private static GemMesh buildSquare()
    {
        MeshBuilder m = new MeshBuilder();
        m.addPrincessCut();
        return m.build();
    }

    /**
     * Builds a triangle mesh.
     *
     * @return triangle mesh
     */
    private static GemMesh buildTriangle()
    {
        MeshBuilder m = new MeshBuilder();
        m.addTriangleBejeweled();
        return m.build();
    }

    /**
     * Builds a rhombus/diamond mesh.
     *
     * @return rhombus/diamond mesh
     */
    private static GemMesh buildRhombusDiamond()
    {
        MeshBuilder m = new MeshBuilder();
        m.addRhombusDiamondBejeweled();
        return m.build();
    }

    /**
     * Builds a faceted sphere mesh.
     *
     * @return faceted sphere mesh
     */
    private static GemMesh buildFacetedSphere()
    {
        MeshBuilder m = new MeshBuilder();
        m.addRoundBrilliant(20);
        return m.build();
    }

    /**
     * Builds a front hex mesh.
     *
     * @return front hex mesh
     */
    private static GemMesh buildFrontHex()
    {
        MeshBuilder m = new MeshBuilder();
        m.addFrontHexBejeweled();
        return m.build();
    }

    /**
     * Builder for gem meshes.
     */
    private static final class MeshBuilder
    {
        private static final float FRONT_Z = 0.14f;
        private static final float BACK_Z = -0.06f;

        private final List<Float> verts = new ArrayList<>();
        private final List<Float> norms = new ArrayList<>();

        /**
         * Builds a gem mesh.
         *
         * @return gem mesh
         */
        GemMesh build()
        {
            float[] v = new float[verts.size()];
            float[] n = new float[norms.size()];
            for (int i = 0; i < v.length; i++)
            {
                v[i] = verts.get(i);
                n[i] = norms.get(i);
            }
            return new GemMesh(v, n);
        }

        /**
         * Adds a shield bejeweled mesh.
         */
        void addShieldBejeweled()
        {
            float top = 0.46f;
            float crownMid = 0.14f;
            float shoulder = 0.04f;
            float girdle = -0.04f;
            float bottom = -0.56f;
            float topHalf = 0.4f;
            float shoulderHalf = 0.58f;
            float tableHalf = 0.24f;

            addSlabTri(0, top, -topHalf, top, topHalf, top, FRONT_Z, BACK_Z);
            addSlabTri(0, top, topHalf, top, shoulderHalf, shoulder, FRONT_Z, BACK_Z);
            addSlabTri(0, top, shoulderHalf, shoulder, topHalf, crownMid, FRONT_Z, BACK_Z);
            addSlabTri(0, top, topHalf, crownMid, tableHalf, crownMid, FRONT_Z, BACK_Z);
            addSlabTri(0, top, -topHalf, top, -shoulderHalf, shoulder, FRONT_Z, BACK_Z);
            addSlabTri(0, top, -shoulderHalf, shoulder, -topHalf, crownMid, FRONT_Z, BACK_Z);
            addSlabTri(0, top, -topHalf, crownMid, -tableHalf, crownMid, FRONT_Z, BACK_Z);

            addSlabTri(-shoulderHalf * 0.5f, girdle, -shoulderHalf, shoulder, 0, bottom, FRONT_Z, BACK_Z);
            addSlabTri(shoulderHalf * 0.5f, girdle, shoulderHalf, shoulder, 0, bottom, FRONT_Z, BACK_Z);
            addSlabTri(0, girdle, -shoulderHalf * 0.46f, girdle, shoulderHalf * 0.46f, girdle, FRONT_Z, BACK_Z);
            addSlabTri(-shoulderHalf * 0.46f, girdle, -shoulderHalf, shoulder, -shoulderHalf * 0.5f, girdle,
                    FRONT_Z, BACK_Z);
            addSlabTri(shoulderHalf * 0.46f, girdle, shoulderHalf, shoulder, shoulderHalf * 0.5f, girdle,
                    FRONT_Z, BACK_Z);
            addSlabTri(0, girdle, -shoulderHalf * 0.46f, girdle, 0, bottom, FRONT_Z, BACK_Z);
            addSlabTri(0, girdle, shoulderHalf * 0.46f, girdle, 0, bottom, FRONT_Z, BACK_Z);
        }

        /**
         * Adds a princess cut mesh.
         *
         * @return princess cut mesh
         */
        void addPrincessCut()
        {
            float half = 0.52f;
            float tableHalf = 0.24f;
            float tableY = 0.4f;
            float crownBreak = 0.18f;
            float girdleY = 0.02f;
            float bottom = -0.54f;

            addSlabQuad(-tableHalf, tableY, tableHalf, tableY, tableHalf, tableY, -tableHalf, tableY,
                    FRONT_Z, BACK_Z);

            addSlabTri(-tableHalf, tableY, 0, tableY, -half, crownBreak, FRONT_Z, BACK_Z);
            addSlabTri(0, tableY, tableHalf, tableY, half, crownBreak, FRONT_Z, BACK_Z);
            addSlabTri(-tableHalf, tableY, -half, crownBreak, 0, tableY, FRONT_Z, BACK_Z);
            addSlabTri(tableHalf, tableY, 0, tableY, half, crownBreak, FRONT_Z, BACK_Z);

            addSlabTri(-tableHalf, tableY, -tableHalf, tableY, -half, crownBreak, FRONT_Z, BACK_Z);
            addSlabTri(tableHalf, tableY, -tableHalf, tableY, 0, tableY, FRONT_Z, BACK_Z);
            addSlabTri(-tableHalf, tableY, tableHalf, tableY, 0, tableY, FRONT_Z, BACK_Z);
            addSlabTri(tableHalf, tableY, tableHalf, tableY, half, crownBreak, FRONT_Z, BACK_Z);

            addSlabQuad(-half, crownBreak, half, crownBreak, half, girdleY, -half, girdleY, FRONT_Z, BACK_Z);

            addSlabTri(-half, girdleY, half, girdleY, half * 0.7f, bottom, FRONT_Z, BACK_Z);
            addSlabTri(-half, girdleY, half * 0.7f, bottom, -half * 0.7f, bottom, FRONT_Z, BACK_Z);
            addSlabTri(-half, girdleY, 0, girdleY, 0, bottom, FRONT_Z, BACK_Z);
            addSlabTri(half, girdleY, 0, girdleY, 0, bottom, FRONT_Z, BACK_Z);
            addSlabTri(-half, girdleY, -half * 0.7f, bottom, 0, bottom, FRONT_Z, BACK_Z);
            addSlabTri(half, girdleY, 0, bottom, half * 0.7f, bottom, FRONT_Z, BACK_Z);
        }

        /**
         * Adds a round brilliant mesh.
         *
         * @param segments number of segments
         * @return round brilliant mesh
         */
        void addRoundBrilliant(int segments)
        {
            float radius = 0.54f;
            float tableR = 0.22f;
            float[][] table = circleXY(tableR, FRONT_Z, segments);
            float[][] outerFront = circleXY(radius, FRONT_Z, segments);
            float[][] outerMid = circleXY(radius * 0.88f, FRONT_Z * 0.5f, segments);
            float[][] outerBack = circleXY(radius * 0.92f, BACK_Z, segments);

            for (int i = 0; i < segments; i++)
            {
                int next = (i + 1) % segments;
                addSlabTri(0, 0.08f, table[i][0], table[i][1], table[next][0], table[next][1], FRONT_Z, BACK_Z);
                addSlabQuad(
                        table[i][0], table[i][1], table[next][0], table[next][1],
                        outerMid[next][0], outerMid[next][1], outerMid[i][0], outerMid[i][1],
                        FRONT_Z, BACK_Z);
                addSlabQuad(
                        outerMid[i][0], outerMid[i][1], outerMid[next][0], outerMid[next][1],
                        outerFront[next][0], outerFront[next][1], outerFront[i][0], outerFront[i][1],
                        FRONT_Z, BACK_Z);
                addQuadWall(
                        outerFront[i][0], outerFront[i][1], outerFront[i][2],
                        outerFront[next][0], outerFront[next][1], outerFront[next][2],
                        outerBack[next][0], outerBack[next][1], outerBack[next][2],
                        outerBack[i][0], outerBack[i][1], outerBack[i][2]);
            }

            for (int i = 0; i < segments; i++)
            {
                int next = (i + 1) % segments;
                addTriangle(0, 0, BACK_Z,
                        outerBack[i][0], outerBack[i][1], outerBack[i][2],
                        outerBack[next][0], outerBack[next][1], outerBack[next][2]);
            }
        }

        /**
         * Adds a circle XY mesh.
         *
         * @param radius radius
         * @param z z coordinate
         * @param segments number of segments
         * @return circle XY mesh
         */
        private float[][] circleXY(float radius, float z, int segments)
        {
            float[][] pts = new float[segments][3];
            for (int i = 0; i < segments; i++)
            {
                double angle = Math.PI * 2 * i / segments - Math.PI / 2;
                pts[i][0] = (float) Math.cos(angle) * radius;
                pts[i][1] = (float) Math.sin(angle) * radius;
                pts[i][2] = z;
            }
            return pts;
        }

        /**
         * Adds a triangle bejeweled mesh.
         *
         * @return triangle bejeweled mesh
         */
        void addTriangleBejeweled()
        {
            float top = 0.5f;
            float band = 0.02f;
            float girdle = 0.08f;
            float bottom = -0.52f;
            float halfW = 0.56f;

            addSlabTri(0, top, -halfW * 0.38f, band, halfW * 0.38f, band, FRONT_Z, BACK_Z);

            addSlabTri(0, top, -halfW * 0.55f, band, -halfW, bottom - 0.02f, FRONT_Z, BACK_Z);
            addSlabTri(0, top, -halfW, bottom - 0.02f, -halfW * 0.35f, girdle, FRONT_Z, BACK_Z);
            addSlabTri(0, top, halfW * 0.55f, band, halfW, bottom - 0.02f, FRONT_Z, BACK_Z);
            addSlabTri(0, top, halfW, bottom - 0.02f, halfW * 0.35f, girdle, FRONT_Z, BACK_Z);

            addSlabTri(-halfW * 0.55f, girdle, halfW * 0.55f, girdle, halfW * 0.45f, bottom, FRONT_Z, BACK_Z);
            addSlabTri(-halfW * 0.55f, girdle, halfW * 0.45f, bottom, -halfW * 0.45f, bottom, FRONT_Z, BACK_Z);
            addSlabTri(-halfW * 0.35f, girdle, halfW * 0.35f, girdle, 0, bottom, FRONT_Z, BACK_Z);
        }

        /**
         * Adds a rhombus/diamond bejeweled mesh.
         *
         * @return rhombus/diamond bejeweled mesh
         */
        void addRhombusDiamondBejeweled()
        {
            float top = 0.5f;
            float mid = 0.0f;
            float girdle = 0.08f;
            float bottom = -0.52f;
            float halfW = 0.52f;
            float tableW = 0.26f;

            addSlabTri(0, top, -tableW, mid - 0.02f, tableW, mid - 0.02f, FRONT_Z, BACK_Z);

            addSlabTri(0, top, -halfW, mid, -tableW, mid - 0.02f, FRONT_Z, BACK_Z);
            addSlabTri(0, top, -tableW, mid - 0.02f, 0, mid - 0.08f, FRONT_Z, BACK_Z);
            addSlabTri(0, top, halfW, mid, tableW, mid - 0.02f, FRONT_Z, BACK_Z);
            addSlabTri(0, top, tableW, mid - 0.02f, 0, mid - 0.08f, FRONT_Z, BACK_Z);

            addSlabTri(0, bottom, halfW * 0.55f, girdle, 0, girdle + 0.02f, FRONT_Z, BACK_Z);
            addSlabTri(0, bottom, 0, girdle + 0.02f, -halfW * 0.55f, girdle, FRONT_Z, BACK_Z);
            addSlabTri(-halfW, mid, halfW, mid, 0, mid - 0.06f, FRONT_Z, BACK_Z);

            addSlabTri(-halfW, mid, -halfW * 0.55f, girdle, 0, bottom, FRONT_Z, BACK_Z);
            addSlabTri(-halfW * 0.55f, girdle, 0, girdle + 0.02f, 0, bottom, FRONT_Z, BACK_Z);
            addSlabTri(halfW, mid, halfW * 0.55f, girdle, 0, bottom, FRONT_Z, BACK_Z);
            addSlabTri(halfW * 0.55f, girdle, 0, girdle + 0.02f, 0, bottom, FRONT_Z, BACK_Z);
        }

        /**
         * Adds a front hex bejeweled mesh.
         *
         * @return front hex bejeweled mesh
         */
        void addFrontHexBejeweled()
        {
            float rx = 0.58f;
            float ry = 0.5f;
            float[][] table = hexFlatTopXY(rx * 0.5f, ry * 0.5f, FRONT_Z);
            float[][] outerFront = hexFlatTopXY(rx, ry, FRONT_Z);
            float[][] outerBack = hexFlatTopXY(rx * 0.94f, ry * 0.94f, BACK_Z);

            for (int i = 0; i < 6; i++)
            {
                int next = (i + 1) % 6;
                addSlabTri(0, 0.06f, table[i][0], table[i][1], table[next][0], table[next][1], FRONT_Z, BACK_Z);
                addSlabQuad(
                        table[i][0], table[i][1], table[next][0], table[next][1],
                        outerFront[next][0], outerFront[next][1], outerFront[i][0], outerFront[i][1],
                        FRONT_Z, BACK_Z);
                addQuadWall(
                        outerFront[i][0], outerFront[i][1], outerFront[i][2],
                        outerFront[next][0], outerFront[next][1], outerFront[next][2],
                        outerBack[next][0], outerBack[next][1], outerBack[next][2],
                        outerBack[i][0], outerBack[i][1], outerBack[i][2]);
            }

            for (int i = 0; i < 6; i++)
            {
                int next = (i + 1) % 6;
                addTriangle(0, 0, BACK_Z,
                        outerBack[i][0], outerBack[i][1], outerBack[i][2],
                        outerBack[next][0], outerBack[next][1], outerBack[next][2]);
            }
        }

        /**
         * Adds a hex flat top XY mesh.
         *
         * @param rx radius in x direction
         * @param ry radius in y direction
         * @param z z coordinate
         * @return hex flat top XY mesh
         */
        private float[][] hexFlatTopXY(float rx, float ry, float z)
        {
            float[][] pts = new float[6][3];
            for (int i = 0; i < 6; i++)
            {
                double angle = Math.PI / 6.0 + Math.PI / 3.0 * i;
                pts[i][0] = (float) Math.cos(angle) * rx;
                pts[i][1] = (float) Math.sin(angle) * ry;
                pts[i][2] = z;
            }
            return pts;
        }

        /**
         * Adds a slab tri mesh.
         *
         * @param x1 x1 coordinate
         * @param y1 y1 coordinate
         * @param x2 x2 coordinate
         * @param y2 y2 coordinate
         * @param x3 x3 coordinate
         * @param y3 y3 coordinate
         * @param zFront z front coordinate
         * @param zBack z back coordinate
         */
        private void addSlabTri(float x1, float y1, float x2, float y2, float x3, float y3,
                                float zFront, float zBack)
        {
            addTriangle(x1, y1, zFront, x2, y2, zFront, x3, y3, zFront);
            addTriangle(x1, y1, zBack, x3, y3, zBack, x2, y2, zBack);
            addQuadWall(x1, y1, zFront, x2, y2, zFront, x2, y2, zBack, x1, y1, zBack);
            addQuadWall(x2, y2, zFront, x3, y3, zFront, x3, y3, zBack, x2, y2, zBack);
            addQuadWall(x3, y3, zFront, x1, y1, zFront, x1, y1, zBack, x3, y3, zBack);
        }

        /**
         * Adds a slab quad mesh.
         *
         * @param x1 x1 coordinate
         * @param y1 y1 coordinate
         * @param x2 x2 coordinate
         * @param y2 y2 coordinate
         * @param x3 x3 coordinate
         * @param y3 y3 coordinate
         * @param x4 x4 coordinate
         * @param y4 y4 coordinate
         * @param zFront z front coordinate
         * @param zBack z back coordinate
         */
        private void addSlabQuad(float x1, float y1, float x2, float y2,
                                 float x3, float y3, float x4, float y4,
                                 float zFront, float zBack)
        {
            addTriangle(x1, y1, zFront, x2, y2, zFront, x3, y3, zFront);
            addTriangle(x1, y1, zFront, x3, y3, zFront, x4, y4, zFront);
            addTriangle(x1, y1, zBack, x3, y3, zBack, x2, y2, zBack);
            addTriangle(x1, y1, zBack, x4, y4, zBack, x3, y3, zBack);
            addQuadWall(x1, y1, zFront, x2, y2, zFront, x2, y2, zBack, x1, y1, zBack);
            addQuadWall(x2, y2, zFront, x3, y3, zFront, x3, y3, zBack, x2, y2, zBack);
            addQuadWall(x3, y3, zFront, x4, y4, zFront, x4, y4, zBack, x3, y3, zBack);
            addQuadWall(x4, y4, zFront, x1, y1, zFront, x1, y1, zBack, x4, y4, zBack);
        }

        /**
         * Adds a quad wall mesh.
         *
         * @param x1 x1 coordinate
         * @param y1 y1 coordinate
         * @param z1 z1 coordinate
         * @param x2 x2 coordinate
         * @param y2 y2 coordinate
         * @param z2 z2 coordinate
         * @param x3 x3 coordinate
         * @param y3 y3 coordinate
         * @param z3 z3 coordinate
         * @param x4 x4 coordinate
         * @param y4 y4 coordinate
         * @param z4 z4 coordinate
         */
        private void addQuadWall(float x1, float y1, float z1,
                                 float x2, float y2, float z2,
                                 float x3, float y3, float z3,
                                 float x4, float y4, float z4)
        {
            addTriangle(x1, y1, z1, x2, y2, z2, x3, y3, z3);
            addTriangle(x1, y1, z1, x3, y3, z3, x4, y4, z4);
        }

        /**
         * Adds a triangle mesh.
         *
         * @param x1 x1 coordinate
         * @param y1 y1 coordinate
         * @param z1 z1 coordinate
         * @param x2 x2 coordinate
         * @param y2 y2 coordinate
         * @param z2 z2 coordinate
         * @param x3 x3 coordinate
         * @param y3 y3 coordinate
         * @param z3 z3 coordinate
         */
        private void addTriangle(float x1, float y1, float z1,
                                 float x2, float y2, float z2,
                                 float x3, float y3, float z3)
        {
            float ux = x2 - x1;
            float uy = y2 - y1;
            float uz = z2 - z1;
            float vx = x3 - x1;
            float vy = y3 - y1;
            float vz = z3 - z1;
            float nx = uy * vz - uz * vy;
            float ny = uz * vx - ux * vz;
            float nz = ux * vy - uy * vx;
            float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (len > 0.0001f)
            {
                nx /= len;
                ny /= len;
                nz /= len;
            }
            addVertex(x1, y1, z1, nx, ny, nz);
            addVertex(x2, y2, z2, nx, ny, nz);
            addVertex(x3, y3, z3, nx, ny, nz);
        }

        /**
         * Adds a vertex mesh.
         *
         * @param x x coordinate
         * @param y y coordinate
         * @param z z coordinate
         * @param nx nx coordinate
         * @param ny ny coordinate
         * @param nz nz coordinate
         */
        private void addVertex(float x, float y, float z, float nx, float ny, float nz)
        {
            verts.add(x);
            verts.add(y);
            verts.add(z);
            norms.add(nx);
            norms.add(ny);
            norms.add(nz);
        }
    }
}
