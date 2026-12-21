package gg.moonflower.etched.api.util;

import gg.moonflower.etched.lib.jaad.aac.Decoder;
import gg.moonflower.etched.lib.jaad.aac.SampleBuffer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.sound.sampled.AudioFormat;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/**
 * Dynamically converts AAC audio stored in fragmented MP4 (as served by HLS streams with an init segment) to raw audio
 * as the stream is read.
 * <p>
 * Only the first audio track is decoded. Encrypted tracks are rejected with an {@link EncryptedAudioException}.
 *
 * @author Ocelot
 */
public class Mp4AacInputStream extends InputStream {

    private static final int MAX_BOX_SIZE = 64 * 1024 * 1024;

    private final DataInputStream source;
    private final Deque<byte[]> frames;
    private final SampleBuffer sampleBuffer;

    private Decoder decoder;
    private int trackId;
    private int defaultSampleSize;
    private long position;
    // Sample table of a regular (non-fragmented) file: absolute offset and size of every sample
    private long[] sampleOffsets;
    private int[] sampleSizes;
    private int nextSample;
    private final List<Map.Entry<Long, byte[]>> pendingMdats = new ArrayList<>();
    private ByteBuffer buffer;
    private AudioFormat format;
    private boolean eof;

    public Mp4AacInputStream(InputStream source) throws IOException {
        this.source = new DataInputStream(source);
        this.frames = new ArrayDeque<>();
        this.sampleBuffer = new SampleBuffer();
        this.sampleBuffer.setBigEndian(false);
        this.buffer = ByteBuffer.allocate(0);
        this.trackId = -1;

        if (this.fillBuffer()) {
            throw new IOException("No AAC audio was found");
        }
    }

    /**
     * Checks whether the specified header looks like the start of an MP4 file.
     *
     * @param header The first bytes of the file
     * @param length The number of valid bytes in the header
     * @return Whether the data should be read as MP4
     */
    public static boolean isMp4(byte[] header, int length) {
        if (length < 8) {
            return false;
        }
        String type = new String(header, 4, 4, java.nio.charset.StandardCharsets.ISO_8859_1);
        return type.equals("ftyp") || type.equals("styp") || type.equals("moov") || type.equals("moof");
    }

    /**
     * Decodes the next frame into the buffer.
     *
     * @return Whether the end of the stream was reached
     */
    private boolean fillBuffer() throws IOException {
        while (this.frames.isEmpty()) {
            if (this.eof || !this.readBox()) {
                this.eof = true;
                return true;
            }
        }

        if (this.decoder == null) {
            throw new IOException("Audio samples appeared before the codec configuration");
        }

        byte[] frame = this.frames.poll();
        try {
            this.decoder.decodeFrame(frame, this.sampleBuffer);
        } catch (Throwable t) {
            throw new IOException("Failed to decode AAC frame", t);
        }

        if (this.format == null) {
            this.format = new AudioFormat(this.sampleBuffer.getSampleRate(), this.sampleBuffer.getBitsPerSample(), this.sampleBuffer.getChannels(), true, false);
        }
        this.buffer = ByteBuffer.wrap(this.sampleBuffer.getData());
        return false;
    }

    /**
     * Reads the next top-level box.
     *
     * @return Whether a box could be read
     */
    private boolean readBox() throws IOException {
        long size;
        try {
            size = Integer.toUnsignedLong(this.source.readInt());
        } catch (EOFException e) {
            return false;
        }
        String type = readType(this.source);
        int headerSize = 8;
        if (size == 1) {
            size = this.source.readLong();
            headerSize = 16;
        }
        this.position += headerSize;

        if (size == 0) { // Box extends to the end of the stream
            if (type.equals("mdat")) {
                this.readSamples(this.source.readNBytes(MAX_BOX_SIZE), this.position);
            }
            return false;
        }

        long contentSize = size - headerSize;
        if (contentSize < 0) {
            throw new IOException("Invalid box size " + size + " for " + type);
        }

        long contentStart = this.position;
        switch (type) {
            case "moov" -> this.parseMovie(this.readContent(contentSize));
            case "moof" -> this.parseFragment(this.readContent(contentSize));
            case "mdat" -> this.readSamples(this.readContent(contentSize), contentStart);
            default -> this.source.skipNBytes(contentSize);
        }
        this.position = contentStart + contentSize;
        return true;
    }

    private byte[] readContent(long size) throws IOException {
        if (size > MAX_BOX_SIZE) {
            throw new IOException("MP4 box is too large: " + size);
        }
        byte[] data = new byte[(int) size];
        this.source.readFully(data);
        return data;
    }

    private void parseMovie(byte[] moov) throws IOException {
        for (Box trak : Box.children(moov, 0, moov.length)) {
            if (!trak.type.equals("trak")) {
                continue;
            }

            Box mdia = trak.child(moov, "mdia");
            Box tkhd = trak.child(moov, "tkhd");
            Box hdlr = mdia != null ? mdia.child(moov, "hdlr") : null;
            if (tkhd == null || hdlr == null || !"soun".equals(readType(moov, hdlr.contentStart + 8))) {
                continue;
            }

            Box stsd = mdia.path(moov, "minf", "stbl", "stsd");
            if (stsd == null) {
                continue;
            }

            // Full box header + entry count
            List<Box> entries = Box.children(moov, stsd.contentStart + 8, stsd.end);
            if (entries.isEmpty()) {
                continue;
            }

            Box entry = entries.getFirst();
            if (entry.type.equals("enca")) {
                throw new EncryptedAudioException("The audio track is encrypted");
            }
            if (!entry.type.equals("mp4a")) {
                throw new IOException("Unsupported audio codec: " + entry.type);
            }

            // Audio sample entry fields are 28 bytes long
            Box esds = null;
            for (Box child : Box.children(moov, entry.contentStart + 28, entry.end)) {
                if (child.type.equals("esds")) {
                    esds = child;
                    break;
                }
            }
            if (esds == null) {
                throw new IOException("Missing AAC decoder configuration");
            }

            byte[] config = readDecoderSpecificInfo(moov, esds.contentStart + 4, esds.end);
            try {
                this.decoder = new Decoder(config);
            } catch (Throwable t) {
                throw new IOException("Unsupported AAC configuration", t);
            }
            int version = moov[tkhd.contentStart] & 0xFF;
            this.trackId = readInt(moov, tkhd.contentStart + (version == 1 ? 20 : 12));
            this.readSampleTable(moov, stsd);
            break;
        }

        if (this.decoder == null) {
            throw new IOException("No audio track was found");
        }

        Box trex = Box.findPath(moov, 0, moov.length, "mvex", "trex");
        if (trex != null && readInt(moov, trex.contentStart + 4) == this.trackId) {
            this.defaultSampleSize = readInt(moov, trex.contentStart + 16);
        }

        // Media data that appeared before the movie box can be decoded now
        for (Map.Entry<Long, byte[]> entry : this.pendingMdats) {
            this.readSamples(entry.getValue(), entry.getKey());
        }
        this.pendingMdats.clear();
    }

    /**
     * Reads the sample table of a regular MP4 file. Fragmented files have an empty table.
     */
    private void readSampleTable(byte[] moov, Box stsd) throws IOException {
        // stsd is a child of stbl, so search its siblings
        Box stbl = null;
        for (Box box : Box.children(moov, 0, moov.length)) {
            if (box.type.equals("trak")) {
                Box candidate = box.path(moov, "mdia", "minf", "stbl");
                if (candidate != null && candidate.contentStart <= stsd.contentStart && stsd.end <= candidate.end) {
                    stbl = candidate;
                    break;
                }
            }
        }
        if (stbl == null) {
            return;
        }

        Box stsz = stbl.child(moov, "stsz");
        Box stsc = stbl.child(moov, "stsc");
        Box stco = stbl.child(moov, "stco");
        Box co64 = stbl.child(moov, "co64");
        if (stsz == null || stsc == null || (stco == null && co64 == null)) {
            return;
        }

        int constantSize = readInt(moov, stsz.contentStart + 4);
        int sampleCount = readInt(moov, stsz.contentStart + 8);
        if (sampleCount <= 0) {
            return;
        }
        if (sampleCount > 10_000_000) {
            throw new IOException("Invalid sample count: " + sampleCount);
        }

        int[] sizes = new int[sampleCount];
        for (int i = 0; i < sampleCount; i++) {
            sizes[i] = constantSize != 0 ? constantSize : readInt(moov, stsz.contentStart + 12 + i * 4);
        }

        Box chunkBox = co64 != null ? co64 : stco;
        int chunkCount = readInt(moov, chunkBox.contentStart + 4);
        long[] chunkOffsets = new long[Math.max(chunkCount, 0)];
        for (int i = 0; i < chunkOffsets.length; i++) {
            if (co64 != null) {
                int p = co64.contentStart + 8 + i * 8;
                chunkOffsets[i] = ((long) readInt(moov, p) << 32) | Integer.toUnsignedLong(readInt(moov, p + 4));
            } else {
                chunkOffsets[i] = Integer.toUnsignedLong(readInt(moov, stco.contentStart + 8 + i * 4));
            }
        }

        int entryCount = readInt(moov, stsc.contentStart + 4);
        long[] offsets = new long[sampleCount];
        int sample = 0;
        for (int e = 0; e < entryCount && sample < sampleCount; e++) {
            int p = stsc.contentStart + 8 + e * 12;
            int firstChunk = readInt(moov, p) - 1;
            int samplesPerChunk = readInt(moov, p + 4);
            int lastChunk = e + 1 < entryCount ? readInt(moov, p + 12) - 1 : chunkOffsets.length;
            for (int chunk = firstChunk; chunk < lastChunk && chunk < chunkOffsets.length && sample < sampleCount; chunk++) {
                long offset = chunkOffsets[chunk];
                for (int i = 0; i < samplesPerChunk && sample < sampleCount; i++) {
                    offsets[sample] = offset;
                    offset += sizes[sample];
                    sample++;
                }
            }
        }

        this.sampleOffsets = offsets;
        this.sampleSizes = sizes;
    }

    private final List<int[]> pendingRuns = new ArrayList<>();

    private void parseFragment(byte[] moof) throws IOException {
        this.pendingRuns.clear();
        for (Box traf : Box.children(moof, 0, moof.length)) {
            if (!traf.type.equals("traf")) {
                continue;
            }

            Box tfhd = traf.child(moof, "tfhd");
            if (tfhd == null) {
                continue;
            }

            int flags = readInt(moof, tfhd.contentStart) & 0xFFFFFF;
            int pos = tfhd.contentStart + 4;
            int trackId = readInt(moof, pos);
            pos += 4;
            if (this.trackId != -1 && trackId != this.trackId) {
                continue;
            }

            int defaultSize = this.defaultSampleSize;
            if ((flags & 0x01) != 0) pos += 8;
            if ((flags & 0x02) != 0) pos += 4;
            if ((flags & 0x08) != 0) pos += 4;
            if ((flags & 0x10) != 0) defaultSize = readInt(moof, pos);

            for (Box trun : Box.children(moof, traf.contentStart, traf.end)) {
                if (!trun.type.equals("trun")) {
                    continue;
                }

                int trunFlags = readInt(moof, trun.contentStart) & 0xFFFFFF;
                int sampleCount = readInt(moof, trun.contentStart + 4);
                int p = trun.contentStart + 8;
                if ((trunFlags & 0x01) != 0) p += 4;
                if ((trunFlags & 0x04) != 0) p += 4;

                if (sampleCount < 0 || sampleCount > 1_000_000) {
                    throw new IOException("Invalid sample count: " + sampleCount);
                }

                int[] sizes = new int[sampleCount];
                for (int i = 0; i < sampleCount; i++) {
                    if ((trunFlags & 0x100) != 0) p += 4;
                    if ((trunFlags & 0x200) != 0) {
                        sizes[i] = readInt(moof, p);
                        p += 4;
                    } else {
                        sizes[i] = defaultSize;
                    }
                    if ((trunFlags & 0x400) != 0) p += 4;
                    if ((trunFlags & 0x800) != 0) p += 4;
                }
                this.pendingRuns.add(sizes);
            }
        }
    }

    private void readSamples(byte[] mdat, long mdatStart) throws IOException {
        if (this.sampleOffsets != null) {
            // Regular file: take every sample that is stored in this box
            while (this.nextSample < this.sampleOffsets.length) {
                long start = this.sampleOffsets[this.nextSample] - mdatStart;
                int size = this.sampleSizes[this.nextSample];
                if (start < 0 || start + size > mdat.length) {
                    break;
                }
                byte[] frame = new byte[size];
                System.arraycopy(mdat, (int) start, frame, 0, size);
                this.frames.add(frame);
                this.nextSample++;
            }
            return;
        }
        if (this.pendingRuns.isEmpty()) {
            if (this.decoder == null) {
                // The movie box comes after the media data
                this.pendingMdats.add(Map.entry(mdatStart, mdat));
            }
            return;
        }

        int pos = 0;
        for (int[] run : this.pendingRuns) {
            for (int size : run) {
                if (size <= 0 || pos + size > mdat.length) {
                    throw new IOException("Sample data is out of bounds");
                }
                byte[] frame = new byte[size];
                System.arraycopy(mdat, pos, frame, 0, size);
                this.frames.add(frame);
                pos += size;
            }
        }
        this.pendingRuns.clear();
    }

    private static byte[] readDecoderSpecificInfo(byte[] data, int start, int end) throws IOException {
        int pos = start;
        while (pos < end) {
            int tag = data[pos++] & 0xFF;
            int length = 0;
            for (int i = 0; i < 4; i++) {
                int b = data[pos++] & 0xFF;
                length = (length << 7) | (b & 0x7F);
                if ((b & 0x80) == 0) {
                    break;
                }
            }

            switch (tag) {
                case 0x03 -> { // ES_Descriptor
                    pos += 2;
                    int flags = data[pos++] & 0xFF;
                    if ((flags & 0x80) != 0) pos += 2;
                    if ((flags & 0x40) != 0) pos += 1 + (data[pos] & 0xFF);
                    if ((flags & 0x20) != 0) pos += 2;
                }
                case 0x04 -> pos += 13; // DecoderConfigDescriptor
                case 0x05 -> { // DecoderSpecificInfo
                    if (pos + length > end) {
                        throw new IOException("Invalid decoder configuration");
                    }
                    byte[] config = new byte[length];
                    System.arraycopy(data, pos, config, 0, length);
                    return config;
                }
                default -> pos += length;
            }
        }
        throw new IOException("Missing AAC decoder configuration");
    }

    private static String readType(DataInputStream stream) throws IOException {
        byte[] type = new byte[4];
        stream.readFully(type);
        return new String(type, java.nio.charset.StandardCharsets.ISO_8859_1);
    }

    private static String readType(byte[] data, int pos) {
        return new String(data, pos, 4, java.nio.charset.StandardCharsets.ISO_8859_1);
    }

    private static int readInt(byte[] data, int pos) throws IOException {
        if (pos < 0 || pos + 4 > data.length) {
            throw new IOException("Unexpected end of MP4 box");
        }
        return ((data[pos] & 0xFF) << 24) | ((data[pos + 1] & 0xFF) << 16) | ((data[pos + 2] & 0xFF) << 8) | (data[pos + 3] & 0xFF);
    }

    @Override
    public int read() throws IOException {
        if (!this.buffer.hasRemaining() && this.fillBuffer()) {
            return -1;
        }
        return ((int) this.buffer.get()) & 0xFF;
    }

    @Override
    public int read(byte @NotNull [] b, int off, int len) throws IOException {
        int read = 0;
        while (read < len) {
            if (!this.buffer.hasRemaining() && this.fillBuffer()) {
                return read > 0 ? read : -1;
            }

            int readLength = Math.min(this.buffer.remaining(), len - read);
            this.buffer.get(b, off + read, readLength);
            read += readLength;
        }

        return read;
    }

    @Override
    public int available() {
        return this.buffer.remaining();
    }

    @Override
    public void close() throws IOException {
        this.source.close();
    }

    public AudioFormat getFormat() {
        return this.format;
    }

    /**
     * Thrown when the audio data is protected by encryption and cannot be played.
     */
    public static class EncryptedAudioException extends IOException {

        public EncryptedAudioException(String message) {
            super(message);
        }
    }

    private record Box(String type, int contentStart, int end) {

        static List<Box> children(byte[] data, int start, int end) throws IOException {
            List<Box> boxes = new ArrayList<>();
            int pos = start;
            while (pos + 8 <= end) {
                long size = Integer.toUnsignedLong(readInt(data, pos));
                String type = readType(data, pos + 4);
                int header = 8;
                if (size == 1) {
                    if (pos + 16 > end) {
                        break;
                    }
                    size = ((long) readInt(data, pos + 8) << 32) | Integer.toUnsignedLong(readInt(data, pos + 12));
                    header = 16;
                } else if (size == 0) {
                    size = end - pos;
                }
                if (size < header || pos + size > end) {
                    throw new IOException("Invalid MP4 box: " + type);
                }
                boxes.add(new Box(type, pos + header, (int) (pos + size)));
                pos += (int) size;
            }
            return boxes;
        }

        static @Nullable Box findPath(byte[] data, int start, int end, String... path) throws IOException {
            Box current = null;
            int s = start;
            int e = end;
            for (String name : path) {
                current = null;
                for (Box box : children(data, s, e)) {
                    if (box.type.equals(name)) {
                        current = box;
                        break;
                    }
                }
                if (current == null) {
                    return null;
                }
                s = current.contentStart;
                e = current.end;
            }
            return current;
        }

        @Nullable Box child(byte[] data, String name) throws IOException {
            return findPath(data, this.contentStart, this.end, name);
        }

        @Nullable Box path(byte[] data, String... path) throws IOException {
            return findPath(data, this.contentStart, this.end, path);
        }
    }
}
