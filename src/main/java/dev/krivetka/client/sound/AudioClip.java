package dev.krivetka.client.sound;

import dev.krivetka.client.KrivetkaClient;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/**
 * A user audio file (OGG Vorbis or WAV/AIFF) decoded to PCM and played through Minecraft's own OpenAL device,
 * so it follows the selected output device. Formats are limited to what the bundled decoders support:
 * OGG via LWJGL stb_vorbis, WAV/AIFF/AU via Java Sound. MP3 and other formats are rejected with an error.
 */
public final class AudioClip {
    private int buffer, source;
    public final String name;
    public final float seconds;

    /** Pre-computed spectrum: SPEC_FPS frames per second, BANDS bands each (0..255). Used by the audio visualizer. */
    public static final int BANDS = 16, SPEC_FPS = 30;
    private byte[] spectrum = new byte[0];
    private int frames;

    private AudioClip(String name, int buffer, float seconds) { this.name = name; this.buffer = buffer; this.seconds = seconds; }

    /** Playback position in seconds (0 when stopped). */
    public float position() {
        if (source == 0) return 0;
        try { return AL10.alGetSourcef(source, org.lwjgl.openal.AL11.AL_SEC_OFFSET); } catch (Throwable t) { return 0; }
    }

    /** Band levels (0..1) at the current playback position; all zero when not playing. */
    public float[] bands() {
        float[] out = new float[BANDS];
        if (!playing() || frames == 0) return out;
        int f = Math.min(frames - 1, Math.max(0, (int) (position() * SPEC_FPS)));
        for (int i = 0; i < BANDS; i++) out[i] = (spectrum[f * BANDS + i] & 0xFF) / 255f;
        return out;
    }

    private static byte[] analyse(ShortBuffer pcm, int channels, int rate, int[] framesOut) {
        int total = pcm.remaining() / channels;
        int hop = Math.max(1, rate / SPEC_FPS), win = 512;
        int frames = Math.max(0, Math.min(total / hop, SPEC_FPS * 60 * 20));
        byte[] out = new byte[frames * BANDS];
        float[] buf = new float[win];
        float[][] cosT = new float[BANDS][win], sinT = new float[BANDS][win];
        for (int b = 0; b < BANDS; b++) {
            double fr = 60 * Math.pow(200, b / (double) (BANDS - 1)); // log-spaced, ~60 Hz .. ~12 kHz
            int k = Math.max(1, Math.min(win / 2 - 1, (int) Math.round(fr * win / rate)));
            for (int i = 0; i < win; i++) { cosT[b][i] = (float) Math.cos(2 * Math.PI * k * i / win); sinT[b][i] = (float) Math.sin(2 * Math.PI * k * i / win); }
        }
        int base = pcm.position();
        for (int f = 0; f < frames; f++) {
            int start = f * hop;
            for (int i = 0; i < win; i++) {
                int idx = start + i;
                float v = 0;
                if (idx < total) for (int c = 0; c < channels; c++) v += pcm.get(base + idx * channels + c);
                buf[i] = (float) (v / channels / 32768.0 * (0.5 - 0.5 * Math.cos(2 * Math.PI * i / (win - 1))));
            }
            for (int b = 0; b < BANDS; b++) {
                float re = 0, im = 0;
                float[] ct = cosT[b], stt = sinT[b];
                for (int i = 0; i < win; i++) { re += buf[i] * ct[i]; im -= buf[i] * stt[i]; }
                double mag = Math.sqrt(re * re + im * im) / (win / 4.0);
                double db = 20 * Math.log10(mag + 1e-6);
                int lv = (int) Math.max(0, Math.min(255, (db + 60) / 60 * 255));
                out[f * BANDS + b] = (byte) lv;
            }
        }
        framesOut[0] = frames;
        return out;
    }

    public static boolean audioAvailable() {
        try { return ALC10.alcGetCurrentContext() != 0L; } catch (Throwable t) { return false; }
    }

    public static boolean supported(String fileName) {
        String n = fileName.toLowerCase(Locale.ROOT);
        return n.endsWith(".ogg") || n.endsWith(".mp3") || n.endsWith(".wav") || n.endsWith(".aiff") || n.endsWith(".aif") || n.endsWith(".au");
    }

    /** Decodes and uploads the file. Throws an exception with a readable message on failure. Must be called on the render thread. */
    public static AudioClip load(Path file) throws Exception {
        if (!Files.isRegularFile(file)) throw new Exception("File not found: " + file.getFileName());
        String n = file.getFileName().toString();
        if (!supported(n)) throw new Exception("Unsupported format (use MP3, OGG or WAV): " + n);
        if (!audioAvailable()) throw new Exception("No audio device");
        if (Files.size(file) > 64L * 1024 * 1024) throw new Exception("File is larger than 64 MB");
        int channels, rate;
        ShortBuffer pcm;
        boolean ogg = n.toLowerCase(Locale.ROOT).endsWith(".ogg");
        if (ogg) {
            try (MemoryStack st = MemoryStack.stackPush()) {
                IntBuffer ch = st.mallocInt(1), sr = st.mallocInt(1);
                pcm = STBVorbis.stb_vorbis_decode_filename(file.toAbsolutePath().toString(), ch, sr);
                if (pcm == null) throw new Exception("Damaged or non-Vorbis OGG file");
                channels = ch.get(0); rate = sr.get(0);
            }
        } else if (n.toLowerCase(Locale.ROOT).endsWith(".mp3")) {
            int[] info = new int[2];
            pcm = decodeMp3(file, info);
            channels = info[0]; rate = info[1];
        } else {
            try (AudioInputStream raw = AudioSystem.getAudioInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
                AudioFormat src = raw.getFormat();
                AudioFormat dst = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, src.getSampleRate(), 16, Math.min(2, src.getChannels()), Math.min(2, src.getChannels()) * 2, src.getSampleRate(), false);
                try (AudioInputStream conv = AudioSystem.getAudioInputStream(dst, raw)) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    conv.transferTo(bo);
                    byte[] bytes = bo.toByteArray();
                    pcm = MemoryUtil.memAllocShort(bytes.length / 2);
                    ShortBuffer sb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
                    pcm.put(sb).flip();
                    channels = dst.getChannels(); rate = (int) dst.getSampleRate();
                }
            } catch (javax.sound.sampled.UnsupportedAudioFileException e) {
                throw new Exception("Unsupported or damaged audio file");
            }
        }
        try {
            if (channels < 1 || channels > 2) throw new Exception("Only mono or stereo audio is supported");
            int buf = AL10.alGenBuffers();
            AL10.alBufferData(buf, channels == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16, pcm, rate);
            int err = AL10.alGetError();
            if (err != AL10.AL_NO_ERROR) { AL10.alDeleteBuffers(buf); throw new Exception("OpenAL error " + err); }
            float secs = pcm.remaining() / (float) channels / rate;
            AudioClip clip = new AudioClip(n, buf, secs);
            int[] fr = new int[1];
            try { clip.spectrum = analyse(pcm, channels, rate, fr); clip.frames = fr[0]; } catch (Throwable ignored) { }
            return clip;
        } finally {
            if (ogg) org.lwjgl.system.libc.LibCStdlib.free(pcm); else MemoryUtil.memFree(pcm);
        }
    }

    /** Pure-Java MP3 decoding with the bundled JLayer library. info[0] = channels, info[1] = sample rate. */
    public static ShortBuffer decodeMp3(Path file, int[] info) throws Exception {
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream(1 << 20);
        int ch = 0, rate = 0;
        try (java.io.InputStream in = new BufferedInputStream(Files.newInputStream(file), 1 << 16)) {
            javazoom.jl.decoder.Bitstream bs = new javazoom.jl.decoder.Bitstream(in);
            javazoom.jl.decoder.Decoder dec = new javazoom.jl.decoder.Decoder();
            javazoom.jl.decoder.Header h;
            int frames = 0;
            while ((h = bs.readFrame()) != null) {
                javazoom.jl.decoder.SampleBuffer sb = (javazoom.jl.decoder.SampleBuffer) dec.decodeFrame(h, bs);
                ch = sb.getChannelCount(); rate = sb.getSampleFrequency();
                short[] b = sb.getBuffer(); int len = sb.getBufferLength();
                for (int i = 0; i < len; i++) { bo.write(b[i] & 0xFF); bo.write((b[i] >> 8) & 0xFF); }
                bs.closeFrame();
                if (++frames > 200_000 || bo.size() > 256 * 1024 * 1024) break;
            }
            bs.close();
        } catch (javazoom.jl.decoder.JavaLayerException e) {
            throw new Exception("Damaged MP3 file");
        }
        if (bo.size() == 0 || ch == 0) throw new Exception("Empty or damaged MP3 file");
        byte[] bytes = bo.toByteArray();
        ShortBuffer pcm = MemoryUtil.memAllocShort(bytes.length / 2);
        pcm.put(ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()).flip();
        info[0] = ch; info[1] = rate;
        return pcm;
    }

    public void play(float volume, boolean loop) {
        if (buffer == 0) return;
        try {
            if (source == 0) source = AL10.alGenSources();
            AL10.alSourceStop(source);
            AL10.alSourcei(source, AL10.AL_BUFFER, buffer);
            AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
            AL10.alSource3f(source, AL10.AL_POSITION, 0, 0, 0);
            AL10.alSourcei(source, AL10.AL_LOOPING, loop ? AL10.AL_TRUE : AL10.AL_FALSE);
            setVolume(volume);
            AL10.alSourcePlay(source);
        } catch (Throwable t) { KrivetkaClient.LOG.warn("Audio playback failed: {}", t.toString()); }
    }

    public void setVolume(float v) { if (source != 0) AL10.alSourcef(source, AL10.AL_GAIN, Math.max(0, Math.min(2, v))); }

    public boolean playing() { return source != 0 && AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) == AL10.AL_PLAYING; }

    public void stop() { if (source != 0) try { AL10.alSourceStop(source); } catch (Throwable ignored) { } }

    public void close() {
        try {
            if (source != 0) { AL10.alSourceStop(source); AL10.alDeleteSources(source); }
            if (buffer != 0) AL10.alDeleteBuffers(buffer);
        } catch (Throwable ignored) { }
        source = 0; buffer = 0;
    }
}
