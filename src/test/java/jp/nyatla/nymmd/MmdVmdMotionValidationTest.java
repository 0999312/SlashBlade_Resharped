package jp.nyatla.nymmd;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MmdVmdMotionValidationTest {
    private static byte[] vmd(int boneKeyFrames, int faceKeyFrames) {
        byte[] header = "Vocaloid Motion Data 0002".getBytes(StandardCharsets.US_ASCII);
        ByteBuffer buffer = ByteBuffer.allocate(30 + 20 + 8).order(ByteOrder.LITTLE_ENDIAN);
        buffer.put(header);
        buffer.put(new byte[30 - header.length]);
        buffer.put(new byte[20]);
        buffer.putInt(boneKeyFrames);
        buffer.putInt(faceKeyFrames);
        return buffer.array();
    }

    private static InputStream chunkedWithoutAvailable(byte[] data) {
        return new InputStream() {
            private final ByteArrayInputStream delegate = new ByteArrayInputStream(data);

            @Override
            public int read() {
                return delegate.read();
            }

            @Override
            public int read(byte[] b, int off, int len) {
                return delegate.read(b, off, Math.min(len, 7));
            }

            @Override
            public int available() {
                return 0;
            }
        };
    }

    @Test
    void readsCompleteStreamEvenWhenAvailableReportsZero() throws Exception {
        MmdVmdMotion_BasicClass motion = new MmdVmdMotion_BasicClass(chunkedWithoutAvailable(vmd(0, 0)));
        assertEquals(0, motion.refMotionDataArray().length);
        assertEquals(0, motion.refFaceDataArray().length);
        assertEquals(0.0f, motion.getMaxFrame());
    }

    @Test
    void rejectsImpossibleBoneKeyFrameCountBeforeAllocating() {
        MmdException error = assertThrows(MmdException.class,
                () -> new MmdVmdMotion_BasicClass(new ByteArrayInputStream(vmd(Integer.MAX_VALUE, 0))));
        assertTrue(error.getMessage().contains("bone keyframe count"), error.getMessage());
    }

    @Test
    void rejectsImpossibleFaceKeyFrameCountBeforeAllocating() {
        MmdException error = assertThrows(MmdException.class,
                () -> new MmdVmdMotion_BasicClass(new ByteArrayInputStream(vmd(0, Integer.MAX_VALUE))));
        assertTrue(error.getMessage().contains("face keyframe count"), error.getMessage());
    }
}
