package com.andrikmetal.eyelocal;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;

/** Exact pre-approved files; no extension guessing, automatic downloads or dynamic catalog. */
final class LocalModels {
    static final long MIB = 1024L * 1024;
    private static final String RUNTIME = "litert-lm-0.18.1-cpu2-probe1";
    static final String PROBE = "Напиши ровно четыре короткие разные строки для титров музыкального видео: ночной город, ветер, первый свет, наступление утра. Одна строка на тему, без номеров, без заголовка и пояснений.";

    enum Profile {
        BASE("qwen25", "Qwen2.5 1.5B", 18,
            "Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.litertlm",
            1597931520L, "faa60663b333290c1496c499828b21d3e3254a788cacd8cce917ce0f761a2dc9",
            2300, 4096, null),
        QWEN3_SMALL("qwen3_17", "Qwen3 1.7B · INT4", 54,
            "Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",
            977184032L, "2a72330b504a6596d53a2c00923c57173b10f1b83e6a541213ffec08d1fc5de8",
            3400, 2048, "https://huggingface.co/litert-community/Qwen3-1.7B/tree/3e71fdc616e563401dead2e0992fbf39c79390f6"),
        QWEN3_LARGE("qwen3_4", "Qwen3 4B · INT4", 55,
            "qwen3_4b_mixed_int4.litertlm",
            2272935936L, "4877b236f09c0b519958612afeb3c6fc6575c7ce56080d0d3a5406150e0ff9ce",
            5200, 2048, "https://huggingface.co/litert-community/Qwen3-4B/tree/69b011704fdc6859cee4413087e4b6487537afbc");

        final String id, label, fileName, sha, release;
        final int request, minimumRamMiB, context;
        final long size;
        Profile(String id, String label, int request, String fileName, long size, String sha,
                int minimumRamMiB, int context, String release) {
            this.id=id; this.label=label; this.request=request; this.fileName=fileName;
            this.size=size; this.sha=sha; this.minimumRamMiB=minimumRamMiB; this.context=context;
            this.release=release;
        }
        boolean experimental() { return this != BASE; }
        String proof(String fingerprint) { return RUNTIME + "|" + sha + "|" + fingerprint; }
    }

    static Profile forRequest(int request) {
        for (Profile p : Profile.values()) if (p.request == request) return p;
        return null;
    }
    static Profile forId(String id) {
        for (Profile p : Profile.values()) if (p.id.equals(id)) return p;
        return Profile.BASE;
    }
    static boolean canActivate(Profile p, boolean installed, String proof, String fingerprint) {
        return installed && (!p.experimental() || p.proof(fingerprint).equals(proof));
    }
    static boolean probeMatches(String result) {
        if (result == null || result.length() > 500) return false;
        ArrayList<String> lines = new ArrayList<>();
        HashSet<String> unique = new HashSet<>();
        for (String line : result.split("\\R")) {
            String trimmed=line.strip();
            if (trimmed.isEmpty()) continue;
            if (trimmed.length() < 5 || trimmed.length() > 85
                    || trimmed.matches("(?s)^(?:[-*#>•~]|\\d+[).:]).*")
                    || trimmed.contains("`") || trimmed.contains("<")
                    || trimmed.codePoints().noneMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.CYRILLIC)
                    || !unique.add(trimmed.toLowerCase(Locale.ROOT))) return false;
            lines.add(trimmed);
        }
        return lines.size() == 4;
    }
    private LocalModels() {}
}
