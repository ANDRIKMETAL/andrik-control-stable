package com.andrikmetal.eyelocal;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import com.google.ai.edge.litertlm.Backend;
import com.google.ai.edge.litertlm.Content;
import com.google.ai.edge.litertlm.Conversation;
import com.google.ai.edge.litertlm.ConversationConfig;
import com.google.ai.edge.litertlm.Engine;
import com.google.ai.edge.litertlm.EngineConfig;
import com.google.ai.edge.litertlm.Message;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** User-selected, offline, read-only Qwen text. No action dispatcher is reachable. */
final class LocalInference implements AutoCloseable {
    static final boolean INCLUDED = true;
    interface Callback { void onResult(boolean ok, String displayText); }

    static final String MODEL_NAME = "Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.litertlm";
    static final long MODEL_SIZE = 1597931520L;
    static final String MODEL_SHA256 = "faa60663b333290c1496c499828b21d3e3254a788cacd8cce917ce0f761a2dc9";
    private static final long MIN_AVAILABLE_RAM = 2300L * 1024 * 1024;
    private static final long ASK_TIMEOUT_MS = 60_000L;
    private static final long IMPORT_TIMEOUT_MS = 15 * 60_000L;
    private static final int MAX_CHARS = 700;
    private static final int MAX_OUTPUT = 4_000;
    private final Context app;
    private final File model;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService work = Executors.newSingleThreadExecutor();
    private final ExecutorService control = Executors.newSingleThreadExecutor();
    private final Object lifecycle = new Object();
    private boolean closed;
    private Operation current;

    private static final class Operation {
        final Callback callback;
        final boolean inference;
        volatile boolean cancelled;
        Conversation conversation; // Protected by lifecycle.
        Runnable timeout;
        Runnable guard;
        Operation(Callback cb, boolean inference) { this.callback = cb; this.inference = inference; }
    }

    LocalInference(Context context) {
        app = context.getApplicationContext();
        model = new File(app.getFilesDir(), "local-model/" + MODEL_NAME);
    }

    boolean isReady() { return model.isFile() && model.length() == MODEL_SIZE; }
    boolean isBusy() { synchronized (lifecycle) { return current != null; } }

    boolean importModel(Uri uri, Callback cb) {
        if (uri == null || !"content".equals(uri.getScheme())) return reject(cb, "Выбери локальный файл модели.");
        return start(cb, false, op -> importChecked(uri, op));
    }

    boolean ask(String question, Callback cb) {
        String input = question == null ? "" : question.strip();
        if (input.isEmpty() || input.length() > MAX_CHARS)
            return reject(cb, "Введи вопрос длиной от 1 до " + MAX_CHARS + " символов.");
        if (!isReady()) return reject(cb, "Сначала импортируй официальную модель Qwen.");
        return start(cb, true, op -> answer(input, op));
    }

    private boolean reject(Callback cb, String text) {
        if (cb != null) main.post(() -> {
            synchronized (lifecycle) { if (closed) return; }
            cb.onResult(false, text);
        });
        return false;
    }

    private interface Job { String run(Operation op) throws Exception; }
    private boolean start(Callback cb, boolean inference, Job job) {
        if (cb == null) throw new IllegalArgumentException("callback");
        Operation op;
        synchronized (lifecycle) {
            if (closed || current != null) return reject(cb, "Дождись завершения текущей задачи.");
            current = op = new Operation(cb, inference);
            op.timeout = () -> stop(op, "Время ожидания истекло.");
            op.guard = () -> {
                if (powerTooHigh()) stop(op, "Модель остановлена: устройство нагрелось или заряд низкий.");
                else synchronized (lifecycle) {
                    if (current == op && !op.cancelled && !closed) main.postDelayed(op.guard, 1000);
                }
            };
            main.postDelayed(op.timeout, inference ? ASK_TIMEOUT_MS : IMPORT_TIMEOUT_MS);
            if (inference) main.post(op.guard);
            work.execute(() -> {
                boolean ok = false;
                String text;
                try {
                    check(op);
                    text = job.run(op);
                    ok = true;
                } catch (ModelIssue issue) {
                    text = issue.getMessage();
                } catch (IOException | SecurityException issue) {
                    text = "Не удалось прочитать файл. Выбери модель в локальной папке «Загрузки».";
                } catch (LinkageError | RuntimeException issue) {
                    text = "Локальный движок не запустился на этом устройстве.";
                } catch (OutOfMemoryError issue) {
                    text = "Для локальной модели не хватило оперативной памяти.";
                } catch (Exception issue) {
                    text = "Локальная операция не выполнена.";
                } finally {
                    main.removeCallbacks(op.timeout);
                    main.removeCallbacks(op.guard);
                }
                finish(op, ok, text);
            });
        }
        return true;
    }

    private void finish(Operation op, boolean ok, String text) {
        main.post(() -> {
            synchronized (lifecycle) {
                if (current == op) current = null;
                if (closed || op.cancelled) return;
            }
            op.callback.onResult(ok, text);
        });
    }

    void cancel() {
        Operation op;
        synchronized (lifecycle) { op = current; }
        if (op != null) stop(op, "Локальная операция остановлена.");
    }

    private void stop(Operation op, String why) {
        synchronized (lifecycle) {
            if (current != op || op.cancelled) return;
            op.cancelled = true;
            main.removeCallbacks(op.timeout);
            main.removeCallbacks(op.guard);
            control.execute(() -> {
                synchronized (lifecycle) {
                    // Lifetime lock prevents a native cancel against a closed conversation.
                    if (op.conversation != null) try { op.conversation.cancelProcess(); }
                    catch (RuntimeException | LinkageError ignored) {}
                }
            });
        }
        if (why != null) main.post(() -> {
            synchronized (lifecycle) { if (closed) return; }
            op.callback.onResult(false, why);
        });
    }

    @Override public void close() {
        synchronized (lifecycle) {
            if (closed) return;
            closed = true;
            if (current != null) stop(current, null);
            work.shutdown();
            control.shutdown();
        }
    }

    private boolean powerTooHigh() {
        PowerManager manager = app.getSystemService(PowerManager.class);
        if (manager != null && manager.getCurrentThermalStatus() >= PowerManager.THERMAL_STATUS_SEVERE) return true;
        Intent b = app.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null) return false;
        int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 0);
        int plugged = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        int temp = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
        return (scale > 0 && level >= 0 && plugged == 0 && level * 100 < 15 * scale) || temp >= 420;
    }

    private void check(Operation op) throws ModelIssue {
        if (op.cancelled) throw new ModelIssue("Остановлено.");
        if (op.inference && powerTooHigh()) throw new ModelIssue("Устройство нагрелось или заряд слишком низкий.");
    }

    private String importChecked(Uri uri, Operation op) throws Exception {
        File parent = model.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("model folder");
        if (parent.getUsableSpace() < MODEL_SIZE + 128L * 1024 * 1024)
            throw new ModelIssue("Для импорта нужно около 1,8 ГБ свободного места.");
        File temporary = File.createTempFile("qwen-", ".partial", parent);
        boolean committed = false;
        try {
            MessageDigest hash = MessageDigest.getInstance("SHA-256");
            long count = 0;
            try (InputStream in = app.getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(temporary)) {
                if (in == null) throw new IOException("input");
                byte[] buffer = new byte[256 * 1024];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    check(op);
                    count += n;
                    if (count > MODEL_SIZE) throw new ModelIssue("Размер файла модели не совпадает.");
                    hash.update(buffer, 0, n);
                    out.write(buffer, 0, n);
                }
                out.getFD().sync();
            }
            if (count != MODEL_SIZE || !MODEL_SHA256.equals(hex(hash.digest())))
                throw new ModelIssue("Файл модели не совпадает с официальной контрольной суммой.");
            synchronized (lifecycle) {
                check(op);
                Files.move(temporary.toPath(), model.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                committed = true;
            }
            return "Официальная модель Qwen проверена и сохранена. Теперь можно задать вопрос без интернета.";
        } finally {
            if (!committed) temporary.delete();
        }
    }

    private String answer(String question, Operation op) throws Exception {
        ActivityManager manager = app.getSystemService(ActivityManager.class);
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        if (manager != null) {
            manager.getMemoryInfo(info);
            if (info.lowMemory || info.availMem < MIN_AVAILABLE_RAM)
                throw new ModelIssue("Не хватает свободной оперативной памяти. Закрой тяжёлые приложения.");
        }
        // CPU only; 4096 comes from the official model configuration. Limit output separately.
        try (Engine engine = new Engine(new EngineConfig(model.getAbsolutePath(),
                new Backend.CPU(2, null), null, null, 4096, null, app.getCacheDir().getAbsolutePath()))) {
            engine.initialize();
            check(op);
            Conversation conversation = engine.createConversation(new ConversationConfig());
            try {
                synchronized (lifecycle) {
                    check(op);
                    op.conversation = conversation;
                }
                Message message = conversation.sendMessage(
                    "Ответь кратко по-русски. Ты показываешь только текст и не управляешь телефоном. Вопрос: " + question,
                    Collections.emptyMap(), null, null, null, 96);
                check(op);
                StringBuilder answer = new StringBuilder();
                for (Content content : message.getContents().getContents()) {
                    if (content instanceof Content.Text) {
                        String t = ((Content.Text) content).getText();
                        answer.append(t, 0, Math.min(t.length(), MAX_OUTPUT - answer.length()));
                    }
                    if (answer.length() >= MAX_OUTPUT) break;
                }
                String result = answer.toString().strip();
                if (result.isEmpty()) throw new ModelIssue("Модель не вернула текст.");
                return result;
            } finally {
                synchronized (lifecycle) {
                    op.conversation = null;
                    conversation.close();
                }
            }
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder s = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) { s.append(Character.forDigit((b >>> 4) & 15, 16)); s.append(Character.forDigit(b & 15, 16)); }
        return s.toString();
    }

    private static final class ModelIssue extends Exception {
        ModelIssue(String message) { super(message); }
    }
}
