package com.termux.app.terminal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.termux.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

@RunWith(RobolectricTestRunner.class)
public class NotificationChimeAssetTest {

    private static final double MAXIMUM_DURATION_SECONDS = 0.30;

    @Test
    public void bundledNotificationChimeFitsTheDurationBudget() throws IOException {
        byte[] oggBytes = readNotificationChime();
        ParsedOggVorbis parsedAudio = parseOggVorbis(oggBytes);

        assertTrue("the Vorbis sample rate must be positive", parsedAudio.sampleRate > 0);
        assertTrue("the bundled resource must be Vorbis", parsedAudio.vorbis);
        assertTrue("the notification chime must be at most 0.30 seconds, but was "
                + parsedAudio.durationSeconds + " seconds",
            parsedAudio.durationSeconds <= MAXIMUM_DURATION_SECONDS);
    }

    private static byte[] readNotificationChime() throws IOException {
        InputStream input = RuntimeEnvironment.getApplication().getResources()
            .openRawResource(R.raw.termux_notification_chime);
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[1024];
            int bytesRead;
            while ((bytesRead = input.read(buffer)) != -1) {
                output.write(buffer, 0, bytesRead);
            }
            return output.toByteArray();
        } finally {
            input.close();
        }
    }

    private static ParsedOggVorbis parseOggVorbis(byte[] oggBytes) {
        int offset = 0;
        long finalGranulePosition = -1;
        ByteArrayOutputStream firstPacket = new ByteArrayOutputStream();
        boolean firstPacketComplete = false;

        while (offset < oggBytes.length) {
            assertEquals("Ogg page capture pattern", "OggS", ascii(oggBytes, offset, 4));
            int segmentCount = unsignedByte(oggBytes, offset + 26);
            int segmentTableOffset = offset + 27;
            int bodyOffset = segmentTableOffset + segmentCount;
            int bodyLength = 0;
            for (int segment = 0; segment < segmentCount; segment++) {
                bodyLength += unsignedByte(oggBytes, segmentTableOffset + segment);
            }
            assertTrue("Ogg page body must fit in the resource", bodyOffset + bodyLength <= oggBytes.length);

            finalGranulePosition = littleEndianLong(oggBytes, offset + 6);
            int packetOffset = bodyOffset;
            for (int segment = 0; segment < segmentCount && !firstPacketComplete; segment++) {
                int segmentLength = unsignedByte(oggBytes, segmentTableOffset + segment);
                firstPacket.write(oggBytes, packetOffset, segmentLength);
                packetOffset += segmentLength;
                if (segmentLength < 255) firstPacketComplete = true;
            }
            offset = bodyOffset + bodyLength;
        }

        byte[] identificationHeader = firstPacket.toByteArray();
        boolean vorbis = identificationHeader.length >= 7
            && "\u0001vorbis".equals(new String(identificationHeader, 0, 7, StandardCharsets.US_ASCII));
        assertTrue("the resource must contain a complete Vorbis identification header", vorbis
            && identificationHeader.length >= 16);
        long sampleRate = littleEndianInt(identificationHeader, 12);
        assertTrue("the Ogg stream must contain a final granule position", finalGranulePosition >= 0);
        return new ParsedOggVorbis(vorbis, sampleRate, (double) finalGranulePosition / sampleRate);
    }

    private static String ascii(byte[] bytes, int offset, int length) {
        return new String(bytes, offset, length, StandardCharsets.US_ASCII);
    }

    private static int unsignedByte(byte[] bytes, int offset) {
        return bytes[offset] & 0xff;
    }

    private static long littleEndianInt(byte[] bytes, int offset) {
        return (long) unsignedByte(bytes, offset)
            | ((long) unsignedByte(bytes, offset + 1) << 8)
            | ((long) unsignedByte(bytes, offset + 2) << 16)
            | ((long) unsignedByte(bytes, offset + 3) << 24);
    }

    private static long littleEndianLong(byte[] bytes, int offset) {
        long value = 0;
        for (int byteIndex = 0; byteIndex < 8; byteIndex++) {
            value |= (long) unsignedByte(bytes, offset + byteIndex) << (byteIndex * 8);
        }
        return value;
    }

    private static final class ParsedOggVorbis {
        final boolean vorbis;
        final long sampleRate;
        final double durationSeconds;

        ParsedOggVorbis(boolean vorbis, long sampleRate, double durationSeconds) {
            this.vorbis = vorbis;
            this.sampleRate = sampleRate;
            this.durationSeconds = durationSeconds;
        }
    }
}
