package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Device-local model manager. Network is not requested; installs are explicitly chosen in SAF. */
final class OfflineModelPanel {
    private final Home home;
    private final LocalInference inference;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TextView status, result;
    private final EditText prompt;
    private final Button ask, cancel;
    private final ModelRow[] rows;
    private final AlertDialog dialog;
    private final Runnable tick = new Runnable() {
        public void run() {
            if (!dialog.isShowing() || home.isDestroyed()) return;
            refresh();
            handler.postDelayed(this, 1500);
        }
    };

    static void show(Home home) {
        if (!LocalInference.INCLUDED || home.isDestroyed() || home.isFinishing()) return;
        if (home.localModel == null) home.localModel = new LocalInference(home);
        new OfflineModelPanel(home, home.localModel).show();
    }

    private OfflineModelPanel(Home h, LocalInference local) {
        home = h;
        inference = local;
        ScrollView scroll = new ScrollView(home);
        LinearLayout body = new LinearLayout(home);
        body.setPadding(Home.px(home, 16), Home.px(home, 10), Home.px(home, 16), Home.px(home, 12));
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);

        text(body, "Модели импортируются из файлов на телефоне. Автозагрузки нет. Сценарий всегда можно ввести вручную.");
        status = text(body, "");
        cancel = button(body, "Остановить локальную модель", inference::cancel);
        rows = new ModelRow[LocalModels.Profile.values().length];
        for (LocalModels.Profile p : LocalModels.Profile.values()) rows[p.ordinal()] = new ModelRow(body, p);

        prompt = new EditText(home);
        prompt.setHint("Задай вопрос по-русски");
        prompt.setFilters(new InputFilter[] { new InputFilter.LengthFilter(700) });
        body.addView(prompt);
        ask = button(body, "Спросить активную модель", this::ask);
        result = text(body, "");
        result.setTextIsSelectable(true);
        dialog = new AlertDialog.Builder(home).setTitle("Офлайн-модели Qwen").setView(scroll)
                .setNegativeButton("Закрыть", null).create();
        dialog.setOnDismissListener(d -> handler.removeCallbacks(tick));
    }

    private void show() {
        dialog.show();
        tick.run();
    }

    private void ask() {
        if (!inference.isReady() || !mayCompute()) return;
        if (Eye.current != null) Eye.current.stopEye();
        result.setText("Модель отвечает на CPU…");
        inference.ask(prompt.getText().toString(), this::onResult);
        refresh();
    }

    private boolean mayCompute() {
        return !inference.isBusy() && !home.reading && !home.film.busy && home.powerReady();
    }

    private void onResult(boolean ok, String answer) {
        if (home.isFinishing() || home.isDestroyed()) return;
        if (!dialog.isShowing()) {
            home.msg(ok ? "Операция Qwen завершена." : answer);
            return;
        }
        result.setText(answer);
        refresh();
    }

    private void refresh() {
        boolean busy = inference.isBusy(), blocked = busy || home.reading || home.film.busy;
        long mem = inference.availableRamBytes(), pss = inference.peakPssKiB();
        String memory = mem < 0 ? "" : "Доступно ОЗУ устройства: " + mem / LocalModels.MIB + " МиБ.\n";
        String measured = pss < 0 ? "" : "Пик PSS процесса по замерам: " + ((pss + 512) / 1024) + " МиБ.\n";
        long ms = inference.elapsedMs();
        String duration = ms < 0 ? "" : "Последний запрос: " + (ms + 500) / 1000 + " с.\n";
        long copied = inference.copiedBytes();
        String progress = copied == 0 ? "" : "Скопировано в приватную папку: " + copied / LocalModels.MIB + " МиБ.\n";
        status.setText(memory + measured + duration + progress
                + (inference.isReady() ? "Активна: " + inference.active().label : "Активной модели нет."));
        cancel.setEnabled(busy);
        ask.setEnabled(!blocked && inference.isReady());
        for (ModelRow row : rows) row.refresh(blocked);
    }

    private TextView text(LinearLayout parent, String value) {
        TextView v = new TextView(home);
        v.setText(value);
        v.setPadding(0, Home.px(home, 6), 0, Home.px(home, 6));
        parent.addView(v);
        return v;
    }

    private Button button(LinearLayout parent, String label, Runnable action) {
        Button item = new Button(home);
        item.setText(label);
        item.setAllCaps(false);
        item.setOnClickListener(v -> action.run());
        parent.addView(item);
        return item;
    }

    private final class ModelRow {
        final LocalModels.Profile profile;
        final TextView description;
        final Button pick, remove, probe, activate;

        ModelRow(LinearLayout parent, LocalModels.Profile p) {
            profile = p;
            description = text(parent, "");
            pick = button(parent, "Импортировать " + p.label, this::pick);
            remove = button(parent, "Удалить локальную копию", () -> {
                if (inference.isBusy()) return;
                new AlertDialog.Builder(home).setTitle("Удалить " + profile.label + "?")
                    .setMessage("Удалится только приватная копия модели. Файл в загрузках и проекты останутся.")
                    .setPositiveButton("Удалить", (d,w) -> {
                        inference.remove(profile, OfflineModelPanel.this::onResult);
                        OfflineModelPanel.this.refresh();
                    })
                    .setNegativeButton("Отмена", null).show();
            });
            probe = p.experimental() ? button(parent, "Проверить " + p.label + " на этом устройстве", () -> {
                if (!mayCompute()) return;
                if (Eye.current != null) Eye.current.stopEye();
                result.setText("Проверяю короткие титры на CPU…");
                inference.probe(profile, OfflineModelPanel.this::onResult);
                OfflineModelPanel.this.refresh();
            }) : null;
            activate = button(parent, "Активировать " + p.label, () -> {
                if (inference.activate(profile)) result.setText("Выбрана " + profile.label + ".");
                OfflineModelPanel.this.refresh();
            });
            if (p.release != null) button(parent, "Скопировать ссылку на точный файл", () -> {
                ClipboardManager cm = home.getSystemService(ClipboardManager.class);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("LiteRT · " + p.label,
                        p.release.replace("/tree/", "/blob/") + "/" + p.fileName));
                    result.setText("Ссылка скопирована. Скачай файл вручную, затем импортируй его сюда.");
                }
            });
        }

        void refresh(boolean blocked) {
            boolean installed = inference.installed(profile), eligible = inference.canActivate(profile);
            String suffix = installed ? (eligible ? "Файл готов" : "Нужна проверка на этом устройстве") : "Не импортирована";
            description.setText(profile.label + (profile.experimental() ? " (эксперимент)" : "") + " · "
                    + (profile.size + LocalModels.MIB - 1) / LocalModels.MIB + " МиБ\n" + suffix + "."
                    + (profile.experimental() ? "\nДля запуска: не менее " + profile.minimumRamMiB + " МиБ доступной ОЗУ." : ""));
            pick.setVisibility(installed ? View.GONE : View.VISIBLE);
            pick.setEnabled(!blocked);
            remove.setVisibility(inference.storedBytes(profile) > 0 ? View.VISIBLE : View.GONE);
            remove.setEnabled(!blocked);
            if (probe != null) {
                probe.setVisibility(installed ? View.VISIBLE : View.GONE);
                probe.setEnabled(!blocked);
            }
            activate.setVisibility(eligible && inference.active() != profile ? View.VISIBLE : View.GONE);
            activate.setEnabled(!blocked);
        }

        private void pick() {
            if (!mayCompute()) return;
            try {
                home.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                        .setType("*/*"), profile.request);
            } catch (Exception e) {
                result.setText("Не удалось открыть «Файлы».");
            }
        }
    }
}
