package com.andrikmetal.eyelocal;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Build;
import android.os.Debug;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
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
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** User-selected, offline, read-only Qwen text. No action dispatcher is reachable. */
final class LocalInference implements AutoCloseable {
    static final boolean INCLUDED = true;
    interface Callback { void onResult(boolean ok, String displayText); }

    private static final long ASK_TIMEOUT_MS = 60_000L;
    private static final long IMPORT_TIMEOUT_MS = 15 * 60_000L;
    private static final int MAX_CHARS = 700;
    private static final int MAX_OUTPUT = 4_000;
    private final Context app;
    private final File modelDirectory;
    private final SharedPreferences preferences;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService work = Executors.newSingleThreadExecutor();
    private final ExecutorService control = Executors.newSingleThreadExecutor();
    private final ScheduledExecutorService sampler = Executors.newSingleThreadScheduledExecutor();
    private final Object lifecycle = new Object();
    private boolean closed;
    private Operation current;
    private volatile long lastPeakPssKiB = -1;
    private volatile long lastElapsedMs = -1;

    private static final class Operation {
        final Callback callback;
        final boolean inference;
        final long started = SystemClock.elapsedRealtime();
        final AtomicLong peakPssKiB = new AtomicLong(-1);
        volatile boolean cancelled;
        volatile long copied;
        boolean committed; // Protected by lifecycle: never report a completed mutation as cancelled.
        Conversation conversation; // Protected by lifecycle.
        Runnable timeout;
        Runnable guard;
        Operation(Callback cb, boolean inference) { this.callback = cb; this.inference = inference; }
    }

    LocalInference(Context context) {
        app = context.getApplicationContext();
        modelDirectory = new File(app.getFilesDir(), "local-model");
        preferences = app.getSharedPreferences("offline-model-v1", Context.MODE_PRIVATE);
    }

    private File file(LocalModels.Profile p) { return new File(modelDirectory, p.fileName); }
    private String proofKey(LocalModels.Profile p) { return "proof." + p.id; }

    LocalModels.Profile active() {
        var p = LocalModels.forId(preferences.getString("active", ""));
        return p.experimental() && !canActivate(p) ? LocalModels.Profile.BASE : p;
    }
    boolean isReady() { return installed(active()); }
    boolean installed(LocalModels.Profile p) {
        File f = file(p);
        return f.isFile() && f.length() == p.size;
    }
    long storedBytes(LocalModels.Profile p) { return file(p).length(); }
    long availableRamBytes() {
        ActivityManager manager = app.getSystemService(ActivityManager.class);
        if (manager == null) return -1;
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        manager.getMemoryInfo(info);
        return info.availMem;
    }
    long copiedBytes() { synchronized (lifecycle) { return current == null ? 0 : current.copied; } }
    long peakPssKiB() {
        synchronized (lifecycle) {
            return current != null && current.inference ? current.peakPssKiB.get() : lastPeakPssKiB;
        }
    }
    long elapsedMs() { return lastElapsedMs; }
    boolean isBusy() { synchronized (lifecycle) { return current != null; } }
    boolean canActivate(LocalModels.Profile p) {
        return LocalModels.canActivate(p, installed(p), preferences.getString(proofKey(p), ""), Build.FINGERPRINT);
    }
    boolean activate(LocalModels.Profile p) {
        synchronized (lifecycle) {
            if (closed || current != null || !canActivate(p)) return false;
            preferences.edit().putString("active", p.id).apply();
            return true;
        }
    }

    boolean importModel(Uri uri, Callback cb) { return importModel(uri, LocalModels.Profile.BASE, cb); }

    boolean importModel(Uri uri, LocalModels.Profile p, Callback cb) {
        if (p == null || uri == null || !"content".equals(uri.getScheme()))
            return reject(cb, "Выбери локальный файл модели.");
        return start(cb, false, op -> importChecked(uri, p, op));
    }

    boolean remove(LocalModels.Profile p, Callback cb) {
        if (p == null) return reject(cb, "Модель не выбрана.");
        return start(cb, false, op -> {
            synchronized (lifecycle) {
                check(op);
                Files.deleteIfExists(file(p).toPath());
                var editor = preferences.edit().remove(proofKey(p));
                if (p.id.equals(preferences.getString("active", ""))) editor.remove("active");
                editor.apply();
                op.committed = true;
            }
            return "Приватная копия удалена. Исходный файл в загрузках не изменён.";
        });
    }

    boolean probe(LocalModels.Profile p, Callback cb) {
        if (p == null || !p.experimental() || !installed(p)) return reject(cb, "Сначала импортируй экспериментальную модель.");
        return start(cb, true, op -> {
            String value = answer(LocalModels.PROBE, p, op, 192);
            long elapsed = SystemClock.elapsedRealtime() - op.started;
            if (!LocalModels.probeMatches(value) || elapsed > 55_000)
                throw new ModelIssue("Проверка не пройдена: ответ или время не соответствуют коротким титрам. Модель не активирована.");
            synchronized (lifecycle) {
                check(op);
                preferences.edit().putString(proofKey(p), p.proof(Build.FINGERPRINT)).apply();
                op.committed = true;
            }
            return "Локальная проверка прошла за " + (elapsed / 1000) + " с. Это не гарантия всех сценариев. Для использования нажми «Активировать».";
        });
    }

    boolean ask(String question, Callback cb) {
        String input = question == null ? "" : question.strip();
        if (input.isEmpty() || input.length() > MAX_CHARS)
            return reject(cb, "Введи вопрос длиной от 1 до " + MAX_CHARS + " символов.");
        var p = active();
        if (!installed(p)) return reject(cb, "Сначала импортируй официальную модель Qwen.");
        return start(cb, true, op -> answer(input, p, op, 96));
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
                long available = availableRamBytes();
                if (powerTooHigh()) stop(op, "Модель остановлена: устройство нагрелось или заряд низкий.");
                else if (available >= 0 && available < 550 * LocalModels.MIB) stop(op, "Модель остановлена: осталось мало свободной ОЗУ.");
                else synchronized (lifecycle) {
                    if (current == op && !op.cancelled && !closed) main.postDelayed(op.guard, 1000);
                }
            };
            main.postDelayed(op.timeout, inference ? ASK_TIMEOUT_MS : IMPORT_TIMEOUT_MS);
            if (inference) main.post(op.guard);
            work.execute(() -> {
                boolean ok = false;
                String text;
                ScheduledFuture<?> samples = null;
                try {
                    check(op);
                    if (inference) samples = sampler.scheduleAtFixedRate(() -> sample(op), 0, 900, TimeUnit.MILLISECONDS);
                    text = job.run(op);
                    ok = true;
                } catch (ModelIssue issue) {
                    text = issue.getMessage();
                } catch (IOException | SecurityException issue) {
                    text = "Не удалось работать с файлом модели. Проверь локальное хранилище.";
                } catch (LinkageError | RuntimeException issue) {
                    text = "Локальный движок не запустился на этом устройстве.";
                } catch (OutOfMemoryError issue) {
                    text = "Для локальной модели не хватило оперативной памяти.";
                } catch (Exception issue) {
                    text = "Локальная операция не выполнена.";
                } finally {
                    if (samples != null) {
                        samples.cancel(false);
                        lastPeakPssKiB = op.peakPssKiB.get();
                        lastElapsedMs = SystemClock.elapsedRealtime() - op.started;
                    }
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
            if (current != op || op.cancelled || op.committed) return;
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
            sampler.shutdown();
        }
    }

    private void sample(Operation op) {
        try {
            long pss = Debug.getPss();
            if (pss > 0) op.peakPssKiB.accumulateAndGet(pss, Math::max);
        } catch (RuntimeException ignored) {
            // Diagnostics may be unavailable on some OS builds; inference still works.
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

    private String importChecked(Uri uri, LocalModels.Profile p, Operation op) throws Exception {
        File model = file(p);
        File parent = modelDirectory;
        if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("model folder");
        if (parent.getUsableSpace() < p.size + 128L * LocalModels.MIB)
            throw new ModelIssue("Для импорта освободи не менее " + ((p.size + 128L * LocalModels.MIB) / LocalModels.MIB + 1) + " МиБ.");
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
                    if (count > p.size) throw new ModelIssue("Размер файла модели не совпадает.");
                    hash.update(buffer, 0, n);
                    out.write(buffer, 0, n);
                    op.copied = count;
                }
                out.getFD().sync();
            }
            if (count != p.size || !p.sha.equals(hex(hash.digest())))
                throw new ModelIssue("Файл модели не совпадает с официальной контрольной суммой.");
            synchronized (lifecycle) {
                check(op);
                Files.move(temporary.toPath(), model.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                committed = true;
                op.committed = true;
                if (p.experimental()) {
                    var editor = preferences.edit().remove(proofKey(p));
                    if (p.id.equals(preferences.getString("active", ""))) editor.remove("active");
                    editor.apply();
                }
            }
            return p.experimental()
                    ? p.label + " проверена по контрольной сумме и сохранена. Запусти проверку на телефоне; модель ещё не активна."
                    : "Официальная модель Qwen проверена и сохранена. Теперь можно задать вопрос без интернета.";
        } finally {
            if (!committed) temporary.delete();
        }
    }

    private String answer(String question, LocalModels.Profile p, Operation op, int maxTokens) throws Exception {
        ActivityManager manager = app.getSystemService(ActivityManager.class);
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        if (manager != null) {
            manager.getMemoryInfo(info);
            if (info.lowMemory || info.availMem < p.minimumRamMiB * LocalModels.MIB)
                throw new ModelIssue("Для " + p.label + " нужно не менее " + p.minimumRamMiB + " МиБ доступной ОЗУ. Закрой тяжёлые приложения.");
        }
        // CPU only; experimental models use a bounded KV cache. No GPU/NPU claim.
        if (!installed(p)) throw new ModelIssue("Модель недоступна.");
        try (Engine engine = new Engine(new EngineConfig(file(p).getAbsolutePath(),
                new Backend.CPU(2, null), null, null, p.context, null, app.getCacheDir().getAbsolutePath()))) {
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
                    p.experimental() ? Map.of("enable_thinking", false) : Collections.emptyMap(), null, null, null, maxTokens);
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
