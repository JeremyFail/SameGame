package com.failprooftech.sound;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.Line;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Plays sound effects and optional background music from embedded MP3 resources
 * with synthesized tone fallbacks when effect files are missing.
 * <p>
 * Short effects are decoded once at startup and replayed from cached PCM data.
 * Background tracks are streamed through a {@link SourceDataLine} so full songs
 * are not held in memory as decoded clips.
 * </p>
 * <p>
 * Place MP3 files under {@code src/main/resources/sounds/} using these names:
 * </p>
 * <ul>
 *   <li>{@code remove1.mp3}, {@code remove2.mp3}, … - tile removal variations</li>
 *   <li>{@code game-end.mp3} - game over</li>
 *   <li>{@code background1.mp3}, {@code background2.mp3}, … - optional background music tracks
 *       (one is chosen at random and the next starts when it finishes; not committed to the repo)</li>
 * </ul>
 */
public final class SoundManager
{

    private static final String SOUND_DIR = "/sounds/";
    private static final int MAX_SOUND_VARIANTS = 99;
    private static final int STREAM_BUFFER_BYTES = 16_384;

    private static final int MIN_VOLUME = 0;
    private static final int MAX_VOLUME = 100;
    private static final int DEFAULT_VOLUME = 100;

    private static final List<String> BACKGROUND_TRACK_NAMES = discoverNumberedVariants("background");
    private static final boolean BACKGROUND_MUSIC_AVAILABLE = !BACKGROUND_TRACK_NAMES.isEmpty();

    private final List<String> removeSoundNames;
    private final Map<String, DecodedSound> cachedEffects = new HashMap<>();
    private final Object backgroundLock = new Object();

    private boolean effectsEnabled = true;
    private boolean backgroundMusicEnabled;
    private int effectsVolume = DEFAULT_VOLUME;
    private int backgroundMusicVolume = DEFAULT_VOLUME;
    private SourceDataLine backgroundLine;
    private int backgroundPlaybackEpoch;
    private String lastBackgroundTrack;

    /**
     * Creates a sound manager, discovers available remove-effect variations, and
     * pre-decodes them for reuse.
     */
    public SoundManager()
    {
        removeSoundNames = discoverRemoveVariants();
        for (String name : removeSoundNames)
        {
            cacheEffect(name);
        }
        cacheEffect("game-end");
    }

    /**
     * Returns whether at least one {@code backgroundN.mp3} track is present in the application resources.
     *
     * @return {@code true} if background music can be played
     */
    public static boolean isBackgroundMusicAvailable()
    {
        return BACKGROUND_MUSIC_AVAILABLE;
    }

    /**
     * Applies sound settings and starts or stops background music as needed.
     *
     * @param effectsEnabled         whether sound effects are enabled
     * @param effectsVolume          sound effects volume from 0 to 100
     * @param backgroundMusicEnabled whether background music is enabled
     * @param backgroundMusicVolume  background music volume from 0 to 100
     */
    public void configure(boolean effectsEnabled, int effectsVolume,
                          boolean backgroundMusicEnabled, int backgroundMusicVolume)
    {
        this.effectsEnabled = effectsEnabled;
        this.effectsVolume = clampVolume(effectsVolume);
        this.backgroundMusicEnabled = backgroundMusicEnabled && BACKGROUND_MUSIC_AVAILABLE;
        this.backgroundMusicVolume = clampVolume(backgroundMusicVolume);
        updateBackgroundMusic();
    }

    /**
     * Updates background music volume on the currently playing line, if any.
     *
     * @param volumePercent volume from 0 to 100
     */
    public void setBackgroundMusicVolume(int volumePercent)
    {
        this.backgroundMusicVolume = clampVolume(volumePercent);
        synchronized (backgroundLock)
        {
            if (backgroundLine != null && backgroundLine.isOpen())
            {
                applyVolume(backgroundLine, backgroundMusicVolume);
            }
        }
    }

    /**
     * Plays a sound effect at the given volume for settings preview.
     *
     * @param baseName      resource base name without extension
     * @param volumePercent volume from 0 to 100
     */
    public void previewEffect(String baseName, int volumePercent)
    {
        if (!playCachedEffect(baseName, volumePercent))
        {
            playResourceAtVolume(baseName, volumePercent);
        }
    }

    /**
     * Plays a random tile-removal sound if sound effects are enabled.
     */
    public void playRemove()
    {
        if (!effectsEnabled)
        {
            return;
        }
        if (removeSoundNames.isEmpty() || !playCachedEffect(pickRemoveSoundName(), effectsVolume))
        {
            playTone(660, 100, volumeScale(effectsVolume) * 0.25);
        }
    }

    /**
     * Plays the game-over sound if sound effects are enabled.
     */
    public void playGameOver()
    {
        if (!effectsEnabled)
        {
            return;
        }
        if (!playCachedEffect("game-end", effectsVolume))
        {
            playTone(220, 300, volumeScale(effectsVolume) * 0.3);
        }
    }

    /**
     * Stops background music and releases audio resources.
     */
    public void shutdown()
    {
        stopBackgroundMusic();
    }

    private void updateBackgroundMusic()
    {
        if (!backgroundMusicEnabled)
        {
            stopBackgroundMusic();
            return;
        }

        synchronized (backgroundLock)
        {
            if (backgroundLine != null && backgroundLine.isOpen())
            {
                applyVolume(backgroundLine, backgroundMusicVolume);
                if (backgroundLine.isActive())
                {
                    return;
                }
            }
        }

        Thread.startVirtualThread(this::startBackgroundMusic);
    }

    private void startBackgroundMusic()
    {
        startBackgroundTrack(pickBackgroundTrackName());
    }

    private void startBackgroundTrack(String trackName)
    {
        synchronized (backgroundLock)
        {
            if (!backgroundMusicEnabled)
            {
                return;
            }

            stopBackgroundMusicInternal();
            int epoch = ++backgroundPlaybackEpoch;
            lastBackgroundTrack = trackName;
            Thread.startVirtualThread(() -> streamBackgroundTrack(trackName, epoch));
        }
    }

    private void streamBackgroundTrack(String trackName, int epoch)
    {
        SourceDataLine line = null;
        try (InputStream raw = openResource(trackName))
        {
            if (raw == null)
            {
                return;
            }

            try (AudioInputStream mp3Stream = AudioSystem.getAudioInputStream(new BufferedInputStream(raw)))
            {
                AudioFormat pcmFormat = toPcmFormat(mp3Stream.getFormat());
                try (AudioInputStream pcmStream = AudioSystem.getAudioInputStream(pcmFormat, mp3Stream))
                {
                    DataLine.Info info = new DataLine.Info(SourceDataLine.class, pcmFormat);
                    line = (SourceDataLine) AudioSystem.getLine(info);
                    line.open(pcmFormat);

                    synchronized (backgroundLock)
                    {
                        if (epoch != backgroundPlaybackEpoch || !backgroundMusicEnabled)
                        {
                            line.close();
                            return;
                        }
                        backgroundLine = line;
                        applyVolume(line, backgroundMusicVolume);
                    }

                    line.start();
                    byte[] buffer = new byte[STREAM_BUFFER_BYTES];
                    int read;
                    while ((read = pcmStream.read(buffer)) >= 0)
                    {
                        synchronized (backgroundLock)
                        {
                            if (epoch != backgroundPlaybackEpoch)
                            {
                                break;
                            }
                        }
                        line.write(buffer, 0, read);
                    }

                    synchronized (backgroundLock)
                    {
                        if (epoch == backgroundPlaybackEpoch)
                        {
                            line.drain();
                        }
                    }
                }
            }
        }
        catch (Exception ex)
        {
            // Fall through to cleanup and optional next track
        }
        finally
        {
            if (line != null)
            {
                synchronized (backgroundLock)
                {
                    if (backgroundLine == line)
                    {
                        backgroundLine = null;
                    }
                }
                line.stop();
                line.close();
            }

            boolean playNext;
            synchronized (backgroundLock)
            {
                playNext = epoch == backgroundPlaybackEpoch && backgroundMusicEnabled;
            }
            if (playNext)
            {
                startBackgroundTrack(pickBackgroundTrackName());
            }
        }
    }

    private void stopBackgroundMusic()
    {
        synchronized (backgroundLock)
        {
            stopBackgroundMusicInternal();
        }
    }

    private void stopBackgroundMusicInternal()
    {
        backgroundPlaybackEpoch++;
        SourceDataLine line = backgroundLine;
        backgroundLine = null;
        if (line != null)
        {
            line.stop();
            line.close();
        }
    }

    private String pickRemoveSoundName()
    {
        return removeSoundNames.get(ThreadLocalRandom.current().nextInt(removeSoundNames.size()));
    }

    private String pickBackgroundTrackName()
    {
        if (BACKGROUND_TRACK_NAMES.size() == 1)
        {
            return BACKGROUND_TRACK_NAMES.get(0);
        }
        String name;
        do
        {
            name = BACKGROUND_TRACK_NAMES.get(ThreadLocalRandom.current().nextInt(BACKGROUND_TRACK_NAMES.size()));
        }
        while (name.equals(lastBackgroundTrack));
        return name;
    }

    private static List<String> discoverRemoveVariants()
    {
        return discoverNumberedVariants("remove");
    }

    private static List<String> discoverNumberedVariants(String prefix)
    {
        List<String> names = new ArrayList<>();
        for (int i = 1; i <= MAX_SOUND_VARIANTS; i++)
        {
            String name = prefix + i;
            if (resourceExists(name))
            {
                names.add(name);
            }
        }
        return List.copyOf(names);
    }

    private void cacheEffect(String baseName)
    {
        try (InputStream raw = openResource(baseName))
        {
            if (raw == null)
            {
                return;
            }
            DecodedSound decoded = decodeMp3ToPcm(raw);
            cachedEffects.put(baseName, decoded);
        }
        catch (Exception ex)
        {
            // Effect unavailable; callers fall back to tones or on-demand decode
        }
    }

    private boolean playCachedEffect(String baseName, int volumePercent)
    {
        DecodedSound decoded = cachedEffects.get(baseName);
        if (decoded == null)
        {
            return false;
        }

        try
        {
            Clip clip = AudioSystem.getClip();
            clip.open(decoded.format(), decoded.pcmData(), 0, decoded.pcmData().length);
            applyVolume(clip, volumePercent);
            clip.addLineListener(event ->
            {
                if (event.getType() == LineEvent.Type.STOP)
                {
                    event.getLine().close();
                }
            });
            clip.start();
            return true;
        }
        catch (Exception ex)
        {
            return false;
        }
    }

    private boolean playResourceAtVolume(String baseName, int volumePercent)
    {
        try (InputStream raw = openResource(baseName))
        {
            if (raw == null)
            {
                return false;
            }
            Clip clip = openClipFromMp3(raw);
            applyVolume(clip, volumePercent);
            clip.addLineListener(event ->
            {
                if (event.getType() == LineEvent.Type.STOP)
                {
                    event.getLine().close();
                }
            });
            clip.start();
            return true;
        }
        catch (Exception ex)
        {
            return false;
        }
    }

    /**
     * Decodes an MP3 resource stream into a clip backed by PCM audio data.
     *
     * @param raw MP3 bytes from the classpath
     * @return an opened clip ready to play
     */
    private static Clip openClipFromMp3(InputStream raw) throws Exception
    {
        DecodedSound decoded = decodeMp3ToPcm(raw);
        Clip clip = AudioSystem.getClip();
        clip.open(decoded.format(), decoded.pcmData(), 0, decoded.pcmData().length);
        return clip;
    }

    private static DecodedSound decodeMp3ToPcm(InputStream raw) throws Exception
    {
        try (AudioInputStream mp3Stream = AudioSystem.getAudioInputStream(new BufferedInputStream(raw)))
        {
            AudioFormat pcmFormat = toPcmFormat(mp3Stream.getFormat());
            try (AudioInputStream pcmStream = AudioSystem.getAudioInputStream(pcmFormat, mp3Stream))
            {
                return new DecodedSound(pcmStream.readAllBytes(), pcmFormat);
            }
        }
    }

    private static AudioFormat toPcmFormat(AudioFormat source)
    {
        return new AudioFormat(
                AudioFormat.Encoding.PCM_SIGNED,
                source.getSampleRate(),
                16,
                source.getChannels(),
                source.getChannels() * 2,
                source.getSampleRate(),
                false);
    }

    private static void applyVolume(Line line, int volumePercent)
    {
        if (!line.isControlSupported(FloatControl.Type.MASTER_GAIN))
        {
            return;
        }
        FloatControl gain = (FloatControl) line.getControl(FloatControl.Type.MASTER_GAIN);
        float min = gain.getMinimum();
        float max = gain.getMaximum();
        int volume = clampVolume(volumePercent);
        if (volume <= 0)
        {
            gain.setValue(min);
            return;
        }
        // Map slider percentage to linear amplitude, then to decibels for perceptually even steps.
        double amplitude = volume / (double) MAX_VOLUME;
        float gainDb = (float) (20.0 * Math.log10(amplitude));
        gain.setValue(Math.max(min, Math.min(max, gainDb)));
    }

    private void playTone(int frequencyHz, int durationMs, double volume)
    {
        Thread.startVirtualThread(() ->
        {
            try
            {
                float sampleRate = 44100f;
                byte[] buffer = generateTone(frequencyHz, durationMs, sampleRate, volume);
                AudioFormat format = new AudioFormat(sampleRate, 8, 1, true, false);
                DataLine.Info info = new DataLine.Info(SourceDataLine.class, format);
                try (SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info))
                {
                    line.open(format);
                    line.start();
                    line.write(buffer, 0, buffer.length);
                    line.drain();
                }
            }
            catch (LineUnavailableException ex)
            {
                // Audio not available
            }
        });
    }

    private static byte[] generateTone(int frequencyHz, int durationMs, float sampleRate, double volume)
    {
        int sampleCount = (int) (sampleRate * durationMs / 1000.0);
        byte[] buffer = new byte[sampleCount];
        for (int i = 0; i < sampleCount; i++)
        {
            double angle = 2.0 * Math.PI * i * frequencyHz / sampleRate;
            buffer[i] = (byte) (Math.sin(angle) * 127 * volume);
        }
        return buffer;
    }

    private static InputStream openResource(String baseName)
    {
        return SoundManager.class.getResourceAsStream(SOUND_DIR + baseName + ".mp3");
    }

    private static boolean resourceExists(String baseName)
    {
        try (InputStream raw = openResource(baseName))
        {
            return raw != null;
        }
        catch (Exception ex)
        {
            return false;
        }
    }

    private static int clampVolume(int volume)
    {
        return Math.max(MIN_VOLUME, Math.min(MAX_VOLUME, volume));
    }

    private static double volumeScale(int volumePercent)
    {
        return clampVolume(volumePercent) / (double) MAX_VOLUME;
    }

    private record DecodedSound(byte[] pcmData, AudioFormat format)
    {
    }
}
