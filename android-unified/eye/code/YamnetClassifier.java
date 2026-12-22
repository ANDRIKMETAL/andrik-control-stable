package com.andrikmetal.eyelocal;

import android.content.Context;

import org.tensorflow.lite.DataType;
import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.Tensor;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;


/** Single-worker, on-device YAMNet classifier. Estimates sound presence; does not separate stems. */
final class YamnetClassifier implements AutoCloseable {
    static final int SAMPLE_RATE = 16_000;
    static final int WINDOW_SAMPLES = 15_600;
    private static final String ASSET = "yamnet.tflite";
    private static final int ASSET_BYTES = 4_126_810;
    private static final String ASSET_SHA256 = "4d8b4a53282dc83ef04e3e7dbc4fbc98082e34e44ed798e16c3a0cdd4c584faf";
    private static final int CLASS_COUNT = 521;

    // Indices from yamnet_label_list.txt embedded in the exact pinned model.
    // These are multi-label sigmoid scores. Use max rather than summing overlapping labels.
    private static final int[] DRUMS = {157, 158, 159, 160, 161, 162, 163, 164, 165, 166, 167};
    private static final int[] GUITAR = {135, 136, 137, 138, 139, 140, 141};
    private static final int[] VOCALS = {24, 25, 26, 27, 28, 29, 30, 31, 32};
    private static final int[] SPEECH = {0, 1, 2, 3, 4, 5, 12};
    private static final int[] ROCK = {214, 215, 216, 217, 218, 219, 220};
    private static final int[] ELECTRONIC = {234, 235, 236, 237, 238, 239, 240, 242};
    private static final int[] ACOUSTIC = {138, 148, 179, 184, 185, 186, 232};

    private static final int[] HARSH_HUMAN = {6, 7, 9, 11, 22, 33, 34};
    private static final int[] GROWLING = {74};
    private static final int[] ANIMAL_CONTEXT = {67, 68, 70, 71, 79, 103, 104, 105};

    record Scores(float drums, float guitar, float vocals, float speech, AudioMarkerGrowl.Labels roughVoice) {}

    private final ByteBuffer modelBytes;
    private final Interpreter interpreter;
    private final ByteBuffer input = ByteBuffer.allocateDirect(WINDOW_SAMPLES * Float.BYTES)
            .order(ByteOrder.nativeOrder());
    private final ByteBuffer output = ByteBuffer.allocateDirect(CLASS_COUNT * Float.BYTES)
            .order(ByteOrder.nativeOrder());
    private boolean closed;

    static YamnetClassifier open(Context context) throws IOException {
        return new YamnetClassifier(loadVerifiedModel(context));
    }

    private YamnetClassifier(ByteBuffer model) throws IOException {
        modelBytes = model;
        Interpreter created = null;
        try {
            created = new Interpreter(modelBytes, new Interpreter.Options().setNumThreads(2));
            if (created.getInputTensorCount() != 1 || created.getOutputTensorCount() != 1
                    || !isFloatTensor(created.getInputTensor(0), WINDOW_SAMPLES)
                    || !isFloatTensor(created.getOutputTensor(0), 1, CLASS_COUNT))
                throw new IOException("Формат входа или выхода YAMNet не совпадает.");
            interpreter = created;
        } catch (IOException | RuntimeException | LinkageError failure) {
            if (created != null) {
                try { created.close(); } catch (RuntimeException | LinkageError ignored) {}
            }
            if (failure instanceof IOException e) throw e;
            throw new IOException("Локальная модель звука не запустилась.", failure);
        }
    }

    Scores classify(float[] window) throws IOException {
        infer(window);
        return new Scores(maxScore(output, DRUMS), maxScore(output, GUITAR),
                maxScore(output, VOCALS), maxScore(output, SPEECH),
                new AudioMarkerGrowl.Labels(maxScore(output,HARSH_HUMAN),maxScore(output,GROWLING),maxScore(output,ANIMAL_CONTEXT)));
    }

    MasterContent.Scores music(float[] window) throws IOException {
        infer(window);
        return new MasterContent.Scores(output.getFloat(132 * Float.BYTES), maxScore(output, ROCK),
                maxScore(output, ELECTRONIC), maxScore(output, VOCALS), maxScore(output, ACOUSTIC));
    }

    private void infer(float[] window) throws IOException {
        if (closed) throw new IOException("Локальная модель закрыта.");
        if (window == null || window.length != WINDOW_SAMPLES)
            throw new IOException("YAMNet ожидает 15 600 отсчётов 16 кГц.");
        input.clear();
        for (float x : window) input.putFloat(Float.isFinite(x) ? Math.max(-1f, Math.min(1f, x)) : 0f);
        input.rewind();
        output.clear();
        try { interpreter.run(input, output); }
        catch (RuntimeException | LinkageError failure) {
            throw new IOException("Локальная модель не смогла классифицировать звук.", failure);
        }
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        interpreter.close();
    }

    private static float maxScore(ByteBuffer scores, int[] indices) {
        float maximum = 0f;
        for (int index : indices) {
            float score = scores.getFloat(index * Float.BYTES);
            if (Float.isFinite(score) && score > maximum) maximum = Math.min(score, 1f);
        }
        return maximum;
    }

    private static String hex(byte[] value) {
        StringBuilder text = new StringBuilder(value.length * 2);
        for (byte b : value) {
            text.append(Character.forDigit((b >>> 4) & 15, 16));
            text.append(Character.forDigit(b & 15, 16));
        }
        return text.toString();
    }

    private static boolean isFloatTensor(Tensor tensor, int... shape) {
        return tensor.dataType() == DataType.FLOAT32 && Arrays.equals(tensor.shape(), shape);
    }

    /** Streaming hash/size check; works with compressed and uncompressed APK assets. */
    private static ByteBuffer loadVerifiedModel(Context context) throws IOException {
        final MessageDigest sha;
        try { sha = MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException unavailable) {
            throw new IOException("Устройство не может проверить модель YAMNet.", unavailable);
        }
        ByteBuffer data = ByteBuffer.allocateDirect(ASSET_BYTES).order(ByteOrder.nativeOrder());
        try (InputStream stream = context.getAssets().open(ASSET)) {
            byte[] chunk = new byte[32 * 1024];
            for (int count; (count = stream.read(chunk)) != -1; ) {
                if (count > data.remaining()) throw new IOException("Размер модели YAMNet изменился.");
                sha.update(chunk, 0, count);
                data.put(chunk, 0, count);
            }
        }
        if (data.hasRemaining() || !ASSET_SHA256.equals(hex(sha.digest())))
            throw new IOException("Размер или контрольная сумма модели YAMNet не совпадает.");
        data.flip();
        return data;
    }
}
