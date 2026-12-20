package com.andrikmetal.eyelocal;

import java.util.HashSet;

public final class LocalModelsTest {
    private static void check(boolean valid, String label) {
        if (!valid) throw new AssertionError(label);
    }
    public static void main(String[] args) {
        var ids = new HashSet<String>();
        var requests = new HashSet<Integer>();
        for (var p : LocalModels.Profile.values()) {
            check(ids.add(p.id) && requests.add(p.request), "catalog uniqueness");
            check(LocalModels.forId(p.id) == p && LocalModels.forRequest(p.request) == p, "round-trip");
            check(p.size > 0 && p.sha.matches("[0-9a-f]{64}"), "exact artifact metadata");
            check(!LocalModels.canActivate(p, false, p.proof("a"), "a"), "must be installed");
            check(LocalModels.canActivate(p, true, p.proof("a"), "a"), "tested");
            if (p.experimental()) {
                check(!LocalModels.canActivate(p, true, "", "a"), "no activation without proof");
                check(!LocalModels.canActivate(p, true, p.proof("a"), "b"), "OS updates invalidate");
                check(!LocalModels.canActivate(p, true, LocalModels.Profile.BASE.proof("a"), "a"), "proof pinned to model");
            }
        }
        check(LocalModels.forId("missing") == LocalModels.Profile.BASE, "no experimental defaults");
        check(LocalModels.forRequest(-1) == null, "request isolation");
        String four = "Ночной перекрёсток\n\r\nВетер будит крыши\r\nПроблеск в окне\nГород встречает утро";
        check(LocalModels.probeMatches(four), "four model lines");
        check(!LocalModels.probeMatches(four + "\nЛишний текст"), "extra output");
        check(!LocalModels.probeMatches("1. " + four), "reject numbering");
        check(!LocalModels.probeMatches("<think>" + four), "reject hidden reasoning");
        check(!LocalModels.probeMatches("Ночь здесь\nНочь здесь\nСвет вдали\nРассвет"), "reject duplicates");
        check(!LocalModels.probeMatches(null), "null");
        System.out.println("LocalModelsTest OK: exact catalog, no default Qwen3, device-scoped proof, bounded draft shape");
    }
}
