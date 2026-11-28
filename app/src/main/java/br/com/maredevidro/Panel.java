package br.com.maredevidro;

import java.util.Random;

final class Panel {
    enum Kind {
        PULSE("Sequência de pulso", "Memorize os quatro sinais. Depois, toque nos números na mesma ordem."),
        TUNE("Sintonia de ressonância", "Arraste o cursor até alinhar as duas ondas. Depois, confirme a frequência."),
        PRESS("Válvula de pressão", "Toque em Travar quando a agulha estiver na faixa verde. Acerte duas vezes.");

        final String label, help;

        Kind(String label, String help) {
            this.label = label;
            this.help = help;
        }
    }

    final Kind kind;
    final int station;
    final Match.Sabotage repair;
    final int[] sequence = {0, 1, 2, 3};
    final float target;
    float time;
    float slider = .5f;
    int progress;
    boolean success;
    String feedback = "";

    Panel(Kind kind, int station, Match.Sabotage repair, Random random) {
        this.kind = kind;
        this.station = station;
        this.repair = repair;
        for (int i = sequence.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int old = sequence[i];
            sequence[i] = sequence[j];
            sequence[j] = old;
        }
        target = .22f + random.nextInt(7) * .09f;
    }

    void step(float seconds) {
        time += seconds;
    }

    boolean preview() {
        return time < 3.2f;
    }

    int lit() {
        int index = (int) (time / .8f);
        return preview() && time % .8f < .62f ? sequence[Math.min(index, 3)] : -1;
    }

    void pulse(int index) {
        if (success || preview()) return;
        if (sequence[progress] == index) {
            success = ++progress == sequence.length;
            feedback = "";
        } else {
            time = 0;
            progress = 0;
            feedback = "Ordem incorreta. A sequência será mostrada novamente.";
        }
    }

    float needle() {
        return (float) (.5 + .46 * Math.sin(time * 2.25 + progress * 2.4));
    }

    boolean aligned() {
        return Math.abs(slider - target) <= .055f;
    }

    void confirm() {
        if (success) return;
        if (kind == Kind.TUNE) {
            success = aligned();
            feedback = success ? "" : "Frequência fora da faixa. Ajuste e confirme novamente.";
        } else if (kind == Kind.PRESS) {
            if (Math.abs(needle() - target) <= .12f) {
                success = ++progress == 2;
                feedback = success ? "" : "Primeira trava acionada.";
            } else {
                progress = 0;
                feedback = "Fora da faixa. As duas travas foram soltas.";
            }
        }
    }
}
