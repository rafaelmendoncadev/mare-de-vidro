package br.com.maredevidro;

import static br.com.maredevidro.Art.*;
import static br.com.maredevidro.GameAudio.Cue.CLICK;
import static br.com.maredevidro.GameAudio.Cue.COUNCIL;
import static br.com.maredevidro.GameAudio.Cue.LOSS;
import static br.com.maredevidro.GameAudio.Cue.SCAN;
import static br.com.maredevidro.GameAudio.Cue.SUCCESS;
import static br.com.maredevidro.Station.*;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class GameView extends View {
    private enum Mode { MENU, BRIEFING, STATION }
    private static final int JOY_X = 116, JOY_Y = 543, JOY_R = 61;
    private static final Locale PT = new Locale("pt", "BR");

    private static final class Hit {
        final float left, top, right, bottom;
        final Runnable run;

        Hit(float left, float top, float right, float bottom, Runnable run) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.run = run;
        }
        boolean contains(float x, float y) {
            return x >= left && x <= right && y >= top && y <= bottom;
        }
    }

    private final Art art = new Art();
    private final List<Hit> hits = new ArrayList<>();
    private final SharedPreferences preferences;
    private final GameAudio audio;
    private Mode mode = Mode.MENU;
    private Match.Choice choice;
    private Match match;
    private Panel panel;
    private boolean paused;
    private boolean sabotagePicker;
    private boolean sound;
    private boolean running;
    private int bots;
    private int selected = Match.UNCAST;
    private int joystick = -1, slider = -1;
    private float inputX, inputY;
    private boolean left, right, up, down;
    private float scale = 1, offsetX, offsetY;
    private float age;
    private long lastFrame;

    GameView(Context context) {
        super(context);
        preferences = context.getSharedPreferences("configuracao", Context.MODE_PRIVATE);
        bots = Math.max(4, Math.min(8, preferences.getInt("bots", 6)));
        int saved = preferences.getInt("papel", 0);
        choice = Match.Choice.values()[Math.max(0, Math.min(saved, Match.Choice.values().length - 1))];
        sound = preferences.getBoolean("som", true);
        audio = new GameAudio(context, sound);
        setFocusableInTouchMode(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        requestFocus();
    }

    void suspend() {
        running = false;
        if (mode == Mode.STATION && match.phase != Match.Phase.END) paused = true;
        resetInput();
        audio.active(false);
    }

    void resume() {
        running = true;
        lastFrame = 0;
        audio.active(true);
        invalidate();
    }

    void close() {
        running = false;
        audio.close();
    }

    boolean back() {
        resetInput();
        if (mode == Mode.MENU) return false;
        if (mode == Mode.BRIEFING || match.phase == Match.Phase.END) {
            menu();
        } else if (paused) {
            paused = false;
        } else if (panel != null) {
            panel = null;
        } else if (sabotagePicker) {
            sabotagePicker = false;
        } else {
            paused = true;
        }
        invalidate();
        return true;
    }

    private void save() {
        preferences.edit().putInt("bots", bots).putInt("papel", choice.ordinal()).putBoolean("som", sound).apply();
    }

    private void toggleSound() {
        sound = !sound;
        audio.enable(sound);
        save();
    }

    private void start() {
        match = new Match(bots, choice, System.nanoTime());
        mode = Mode.BRIEFING;
        panel = null;
        paused = false;
        sabotagePicker = false;
        selected = Match.UNCAST;
        resetInput();
        audio.play(SCAN);
    }

    private void menu() {
        mode = Mode.MENU;
        match = null;
        panel = null;
        paused = false;
        sabotagePicker = false;
        resetInput();
    }

    private void tick(float elapsed) {
        if (mode != Mode.STATION || paused) return;
        Match.Phase before = match.phase;
        Match.Sabotage oldSabotage = match.sabotage;
        int oldTasks = match.done;
        boolean wasActive = match.human.active;
        match.step(elapsed, inputX + (right ? 1 : 0) - (left ? 1 : 0),
            inputY + (down ? 1 : 0) - (up ? 1 : 0));
        if (before != match.phase || (wasActive && !match.human.active)) {
            if (match.phase != Match.Phase.RUN || !match.human.active) {
                panel = null;
                sabotagePicker = false;
                resetInput();
            }
            if (match.phase == Match.Phase.COUNCIL) {
                selected = Match.UNCAST;
                audio.play(COUNCIL);
            } else if (match.phase == Match.Phase.END) {
                outcomeCue();
            } else if (!match.human.active && wasActive) audio.play(LOSS);
        }
        if (oldSabotage != match.sabotage) {
            audio.play(match.sabotage == Match.Sabotage.NONE ? SUCCESS : GameAudio.Cue.ALERT);
            if (panel != null && panel.repair != Match.Sabotage.NONE && panel.repair != match.sabotage) {
                closePanel();
            }
        } else if (match.done != oldTasks && match.phase == Match.Phase.RUN) {
            audio.play(SCAN);
            if (panel != null && panel.station >= 0 && match.completed[panel.station]) closePanel();
        }
        if (panel != null) panel.step(elapsed);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        float elapsed = lastFrame == 0 ? 0 : Math.min(.06f, (now - lastFrame) / 1000f);
        lastFrame = now;
        if (running) {
            age += elapsed;
            tick(elapsed);
        }
        scale = Math.min(getWidth() / (float) W, getHeight() / (float) H);
        offsetX = (getWidth() - W * scale) / 2;
        offsetY = (getHeight() - H * scale) / 2;
        canvas.drawColor(VOID);
        canvas.save();
        canvas.translate(offsetX, offsetY);
        canvas.scale(scale, scale);
        canvas.clipRect(0, 0, W, H);
        art.c = canvas;
        hits.clear();
        art.ocean();
        if (mode == Mode.MENU) drawMenu();
        else if (mode == Mode.BRIEFING) drawBriefing();
        else {
            switch (match.phase) {
                case RUN: drawStation(); break;
                case COUNCIL: drawCouncil(); break;
                case TALLY: drawTally(); break;
                case END: drawEnd(); break;
            }
            if (paused) drawPause();
        }
        canvas.restore();
        if (running) postInvalidateOnAnimation();
    }

    private void button(String label, float l, float t, float r, float b, int color,
                        boolean solid, boolean enabled, Runnable action) {
        art.button(label, l, t, r, b, color, solid, enabled);
        if (enabled) hits.add(new Hit(l, t, r, b, () -> {
            audio.play(CLICK);
            action.run();
        }));
    }

    private void section(String title, float x, float y) {
        art.text(title, x, y, 15, SOFT, art.mono);
    }

    private int roleColor() {
        return match.human.spy ? PEACH : MINT;
    }

    private void drawMenu() {
        art.sonar(942, 355, age);
        art.badge("ESTAÇÃO NÁUTILO", 66, 53, MINT);
        art.text("MARÉ DE", 62, 174, 101, TEXT, art.heavy);
        art.text("VIDRO", 62, 264, 101, MINT, art.heavy);
        art.text("Uma estação submarina. Um infiltrado a bordo.", 68, 314, 23, SOFT, art.regular);
        art.line(68, 350, 596, 350, BORDER, 1);
        section("PAPEL NA PARTIDA", 68, 385);
        Match.Choice[] roles = Match.Choice.values();
        for (int i = 0; i < roles.length; i++) {
            Match.Choice role = roles[i];
            float x = 68 + i * 178;
            button(role.label, x, 399, x + 166, 451, role == Match.Choice.SPY ? PEACH : MINT,
                role == choice, true, () -> {
                    choice = role;
                    save();
                });
        }
        section("PARTICIPANTES", 68, 494);
        button("−", 68, 508, 125, 559, MINT, false, bots > 4, () -> {
            bots = Math.max(4, bots - 1);
            save();
        });
        art.round(132, 508, 364, 559, 9, PANEL);
        art.center("1 pessoa + " + bots + " bots", 248, 540, 20, TEXT, art.bold);
        button("+", 371, 508, 428, 559, MINT, false, bots < 8, () -> {
            bots = Math.min(8, bots + 1);
            save();
        });
        button(sound ? "Som ligado" : "Sem som", 451, 508, 590, 559, SOFT, false, true, this::toggleSound);
        button("Iniciar turno   →", 68, 588, 590, 650, MINT, true, true, this::start);
        art.line(734, 631, 1150, 631, BORDER, 1);
        art.center("JOGO LOCAL  ·  OFFLINE", 942, 660, 15, SOFT, art.mono);
    }

    private void drawBriefing() {
        int color = roleColor();
        art.sonar(956, 350, age * .65f);
        art.card(62, 62, 662, 657, BORDER);
        art.badge("SEU PAPEL", 99, 101, color);
        art.text(match.human.spy ? "INFILTRADO" : "TÉCNICO", 94, 217, 78, color, art.heavy);
        art.text(match.human.spy ? "Derrube a estação sem levantar suspeitas."
            : "Estabilize a estação e descubra o infiltrado.", 101, 263, 24, TEXT, art.bold);
        if (match.human.spy) {
            instruction("01", "Isole participantes longe de testemunhas.", 324, color);
            instruction("02", "Use o blecaute ou sabote a pressão.", 369, color);
            instruction("03", "Confunda o Conselho com uma suspeita plausível.", 414, color);
        } else {
            instruction("01", "Complete os painéis amarelos com a equipe.", 324, color);
            instruction("02", "Relate vestígios e compare os depoimentos.", 369, color);
            instruction("03", "Repare sabotagens antes que a estação ceda.", 414, color);
        }
        art.line(101, 455, 621, 455, BORDER, 1);
        art.text("Arraste o direcional ou toque no piso para se mover.", 101, 494, 18, SOFT, art.regular);
        button("Voltar", 101, 549, 231, 612, SOFT, false, true, this::menu);
        button("Entrar na estação   →", 248, 549, 621, 612, color, true, true, () -> mode = Mode.STATION);
        art.suit(956, 392, color, 5.0f, age, 0, false);
    }

    private void instruction(String number, String value, int y, int color) {
        art.text(number, 101, y, 16, color, art.mono);
        art.text(value, 142, y, 21, SOFT, art.regular);
    }

    private void drawStation() {
        art.station();
        drawStationMarkers();
        drawStationAgents();
        drawStationHeader();
        drawControls();
        if (panel != null) drawPanel();
        else if (sabotagePicker) drawSabotagePicker();
    }

    private void drawStationHeader() {
        art.round(34, 28, 1246, 109, 13, 0xF411242D);
        art.frame(34, 28, 1246, 109, 13, BORDER, 1);
        art.text("NÁUTILO", 53, 63, 31, TEXT, art.heavy);
        art.text(Station.sector(match.human.point), 54, 90, 18, SOFT, art.regular);
        art.badge(match.human.active ? match.human.spy ? "INFILTRADO" : "TÉCNICO" : "OBSERVAÇÃO",
            231, 52, match.human.active ? roleColor() : SOFT);
        section("MANUTENÇÃO", 445, 59);
        art.right(match.done + " / " + CONSOLES.length, 752, 59, 16, MINT, art.mono);
        for (int i = 0; i < CONSOLES.length; i++) {
            float x = 446 + i * 52;
            art.round(x, 73, x + 46, 85, 4, match.completed[i] ? MINT : 0xFF294650);
        }
        art.text(match.activeCount() + " ativos", 829, 75, 22, TEXT, art.bold);
        art.text(time(match.elapsed), 960, 75, 21, SOFT, art.mono);
        button("Pausa", 1090, 44, 1227, 93, SOFT, false, true, () -> {
            paused = true;
            resetInput();
        });
        if (match.sabotage != Match.Sabotage.NONE) {
            int color = match.sabotage == Match.Sabotage.PRESSURE ? ALERT : AMBER;
            String status = match.sabotage == Match.Sabotage.PRESSURE
                ? "Pressão crítica   " + time((float) Math.ceil(match.sabotageLeft))
                : "Blecaute em curso";
            art.round(859, 117, 1246, 156, 8, 0xFF30292C);
            art.frame(859, 117, 1246, 156, 8, alpha(color, 145), 1);
            art.center(status + "  ·  " + match.sabotage.location, 1052, 142, 16, color, art.mono);
        }
    }

    private void drawStationMarkers() {
        boolean blackout = match.sabotage == Match.Sabotage.BLACKOUT && match.human.active;
        if (blackout) {
            art.p.setShader(new android.graphics.RadialGradient(match.human.point.x, match.human.point.y, 315,
                new int[]{0x00061219, 0x45061219, 0xD3061219}, new float[]{0, .37f, .78f},
                android.graphics.Shader.TileMode.CLAMP));
            art.round(220, 137, 1061, 624, 18, WHITE);
            art.p.setShader(null);
        }
        boolean little = !match.human.active;
        for (int i = 0; i < CONSOLES.length; i++) {
            Point point = CONSOLES[i];
            boolean near = match.near(match.human.point, point, Match.INTERACT);
            int color = match.completed[i] ? MINT : AMBER;
            if (blackout && !match.visible(match.human.point, point)) color = alpha(color, 106);
            art.console(point.x, point.y, color, near && !little, match.completed[i]);
        }
        if (!match.called) {
            int color = match.canCall() && !little ? MINT : MUTED;
            art.console(RADIO.x, RADIO.y, color, match.canCall() && !little, false);
            art.center("CHAMADA", RADIO.x, RADIO.y - 17, 10, SOFT, art.mono);
        }
        if (match.sabotage != Match.Sabotage.NONE) {
            Point point = match.sabotage.console();
            int color = match.sabotage == Match.Sabotage.PRESSURE ? ALERT : PEACH;
            art.ring(point.x, point.y, 23 + (float) Math.sin(age * 5) * 3, color, 2);
            art.console(point.x, point.y, color, match.near(match.human.point, point, Match.INTERACT), false);
        }
        if (match.human.destination != null) {
            Point point = match.human.destination;
            art.ring(point.x, point.y, 10, alpha(MINT, 150), 1);
            art.disc(point.x, point.y, 2, MINT);
        }
        for (Match.Trace trace : match.traces) {
            Point point = trace.point;
            if (match.human.active && !match.visible(match.human.point, point)) continue;
            art.ring(point.x, point.y, 17, alpha(ALERT, 125), 1);
            art.poly(ALERT, point.x, point.y - 9, point.x + 9, point.y, point.x, point.y + 9, point.x - 9, point.y);
            art.disc(point.x, point.y, 3, VOID);
        }
    }

    private void drawStationAgents() {
        for (Match.Agent bot : match.agents) {
            if (bot == match.human || !bot.active) continue;
            if (!match.human.active || match.visible(match.human.point, bot.point)) {
                drawAgent(bot, false);
            }
        }
        Match.Agent mark = match.strikeTarget();
        if (mark != null) art.ring(mark.point.x, mark.point.y + 1, 22, PEACH, 2);
        art.ring(match.human.point.x, match.human.point.y + 5, 20, alpha(roleColor(), 165), 1.4f);
        drawAgent(match.human, !match.human.active);
    }

    private void drawAgent(Match.Agent bot, boolean ghost) {
        art.suit(bot.point.x, bot.point.y, bot.color, 1, bot.gait, bot.id, ghost);
        art.center(bot.name, bot.point.x + 1, bot.point.y - 25, 14, VOID, art.bold);
        art.center(bot.name, bot.point.x, bot.point.y - 26, 14, bot.color, art.bold);
    }

    private void drawControls() {
        art.card(30, 154, 210, 292, BORDER);
        section("OBJETIVO", 46, 182);
        if (!match.human.active) {
            rail("Acompanhe", "os trajes ativos.", "A partida segue.", 46, 212, SOFT);
        } else if (match.human.spy) {
            rail("Isole alvos", "sem testemunhas.", "Sabote a estação.", 46, 212, PEACH);
        } else {
            rail("Opere painéis", "e investigue", "os vestígios.", 46, 212, MINT);
        }
        art.disc(JOY_X, JOY_Y, JOY_R + 9, 0x74142630);
        art.ring(JOY_X, JOY_Y, JOY_R, BORDER, 2);
        art.ring(JOY_X, JOY_Y, JOY_R * .66f, 0xFF213C45, 1);
        for (int i = 0; i < 4; i++) {
            art.c.save();
            art.c.rotate(i * 90, JOY_X, JOY_Y);
            art.poly(MUTED, JOY_X - 4, JOY_Y - 50, JOY_X, JOY_Y - 56, JOY_X + 4, JOY_Y - 50);
            art.c.restore();
        }
        art.disc(JOY_X + inputX * 38, JOY_Y + inputY * 38, 23, SURFACE);
        art.ring(JOY_X + inputX * 38, JOY_Y + inputY * 38, 23, MINT, 2);
        art.center("MOVER", JOY_X, 637, 14, SOFT, art.mono);

        Match.Action action = match.action();
        boolean report = match.councilCooldown == 0 && match.human.active && match.nearTrace(match.human, 46) != null;
        String actionText = "Operar";
        if (action == Match.Action.RADIO) actionText = "Convocar";
        else if (action == Match.Action.REPAIR) actionText = "Reparar";
        else if (match.human.spy) actionText = "Disfarçar";
        if (match.human.active) {
            if (match.human.spy) {
                String sabotage = match.sabotageCooldown > 0 ? "Sabotar " + seconds(match.sabotageCooldown) : "Sabotar";
                button(sabotage, 1061, 363, 1246, 413, PEACH, false,
                    match.sabotage == Match.Sabotage.NONE && match.sabotageCooldown == 0, () -> {
                        sabotagePicker = true;
                        stopWalking();
                    });
                Match.Agent target = match.strikeTarget();
                if (target != null) {
                    int observers = match.witnesses(match.human, target);
                    String risk = observers == 0 ? "Alvo sem testemunhas"
                        : observers == 1 ? "1 testemunha próxima" : observers + " testemunhas próximas";
                    art.right(risk, 1244, 345, 16, observers > 0 ? PEACH : MINT, art.regular);
                }
                String isolate = match.strikeCooldown > 0 ? "Isolar " + seconds(match.strikeCooldown) : "Isolar";
                button(isolate, 1061, 425, 1246, 475, PEACH, true, target != null, this::isolate);
            } else {
                art.text("Ações de proximidade", 1062, 448, 16, MUTED, art.regular);
            }
            button("Relatar", 1061, 487, 1246, 537, AMBER, false, report, () -> {
                if (match.report()) councilOpened();
            });
            button(actionText, 1061, 550, 1246, 612, roleColor(), true, action != Match.Action.NONE, this::operate);
        }
        if (match.noticeLeft > 0) {
            art.round(237, 632, 1043, 681, 9, 0xF412282F);
            art.frame(237, 632, 1043, 681, 9, BORDER, 1);
            art.center(match.notice, 640, 662, 19, TEXT, art.bold);
        } else {
            art.center(match.human.active ? "Toque no piso para seguir até um ponto."
                : "Você pode percorrer a estação para observar os demais.", 640, 662, 17, SOFT, art.regular);
        }
    }

    private void rail(String first, String second, String third, int x, int y, int color) {
        art.text(first, x, y, 21, color, art.bold);
        art.text(second, x, y + 29, 19, TEXT, art.regular);
        art.text(third, x, y + 57, 18, SOFT, art.regular);
    }

    private void isolate() {
        if (match.strike(match.human, match.strikeTarget())) {
            if (match.phase == Match.Phase.END) outcomeCue();
            else audio.play(GameAudio.Cue.ALERT);
        }
    }

    private void operate() {
        Match.Action action = match.action();
        if (action == Match.Action.RADIO) {
            if (match.call()) councilOpened();
        } else if (action == Match.Action.PANEL && match.human.spy) {
            stopWalking();
            match.fakeInspection();
        } else {
            panel = match.openPanel();
            if (panel != null) {
                stopWalking();
                audio.play(SCAN);
            }
        }
    }

    private void councilOpened() {
        selected = Match.UNCAST;
        resetInput();
        audio.play(COUNCIL);
    }

    private void stopWalking() {
        match.human.route.clear();
        match.human.destination = null;
        resetInput();
    }

    private void drawSabotagePicker() {
        modal(302, 140, 978, 586, PEACH);
        art.badge("INFILTRADO", 349, 176, PEACH);
        art.text("Sabotar a estação", 348, 278, 58, TEXT, art.heavy);
        art.text("Dínamo · escuridão e visão reduzida", 350, 320, 20, SOFT, art.regular);
        button("Cortar a iluminação", 348, 339, 932, 394, AMBER, false, true,
            () -> sabotage(Match.Sabotage.BLACKOUT));
        art.text("Bombas · 34 segundos para impedir o colapso", 350, 437, 20, SOFT, art.regular);
        button("Sabotar a pressão", 348, 453, 932, 508, ALERT, true, true,
            () -> sabotage(Match.Sabotage.PRESSURE));
        button("Voltar", 793, 522, 932, 567, SOFT, false, true, () -> sabotagePicker = false);
    }

    private void sabotage(Match.Sabotage type) {
        sabotagePicker = false;
        if (match.startSabotage(match.human, type)) audio.play(GameAudio.Cue.ALERT);
    }

    private void modal(float l, float t, float r, float b, int accent) {
        hits.clear();
        art.rect(0, 0, W, H, 0xCC061118);
        art.card(l, t, r, b, alpha(accent, 157));
    }

    private void drawPanel() {
        int color = panel.repair == Match.Sabotage.NONE ? MINT : AMBER;
        modal(241, 101, 1039, 626, color);
        String sector = panel.repair == Match.Sabotage.NONE ? ROOMS[panel.station].name : panel.repair.location;
        art.badge((panel.repair == Match.Sabotage.NONE ? "MANUTENÇÃO · " : "REPARO · ")
            + sector.toUpperCase(PT), 282, 133, color);
        art.text(panel.kind.label, 281, 233, 57, TEXT, art.heavy);
        art.text(panel.kind.help, 285, 267, 20, SOFT, art.regular);
        button("Fechar", 882, 126, 1002, 175, SOFT, false, true, this::closePanel);
        if (panel.repair == Match.Sabotage.PRESSURE) {
            art.right(time((float) Math.ceil(match.sabotageLeft)), 994, 228, 26, ALERT, art.mono);
        }
        if (panel.kind == Panel.Kind.PULSE) drawPulse(color);
        else if (panel.kind == Panel.Kind.TUNE) drawTune(color);
        else drawPressure(color);
        if (!panel.feedback.isEmpty()) art.center(panel.feedback, 640, 590, 17, AMBER, art.regular);
    }

    private void drawPulse(int color) {
        art.center(panel.preview() ? "Observe a sequência" : "Repita a sequência",
            640, 330, 23, TEXT, art.bold);
        for (int i = 0; i < 4; i++) {
            int index = i;
            float x = 323 + i * 163;
            boolean lit = panel.lit() == i;
            String label = Integer.toString(i + 1);
            if (panel.preview()) art.button(label, x, 363, x + 144, 455, lit ? color : SOFT, lit, true);
            else button(label, x, 363, x + 144, 455, color, false, true, () -> {
                panel.pulse(index);
                checkPanel();
            });
        }
        for (int i = 0; i < 4; i++) art.disc(610 + i * 20, 520, 5, i < panel.progress ? color : BORDER);
    }

    private void drawTune(int color) {
        boolean aligned = panel.aligned();
        art.round(319, 298, 961, 428, 9, INK);
        for (int i = 0; i < 7; i++) {
            float x = 336 + i * 101;
            art.line(x, 308, x, 418, SURFACE, 1);
        }
        art.line(333, 363, 947, 363, BORDER, 1);
        wave(panel.target, 0xFF618597);
        wave(panel.slider, aligned ? MINT : PEACH);
        art.line(339, 470, 941, 470, BORDER, 9);
        for (int i = 0; i <= 10; i++) {
            float x = 339 + i * 60.2f;
            art.line(x, 471, x, 483, MUTED, 1);
        }
        float x = 339 + panel.slider * 602;
        art.disc(x, 470, 14, color);
        button(aligned ? "Confirmar frequência" : "Verificar frequência", 481, 509, 799, 562, color,
            aligned, true, this::confirmPanel);
    }

    private void wave(float frequency, int color) {
        float lastX = 334, lastY = 363;
        for (int i = 1; i <= 150; i++) {
            float x = 334 + 612 * i / 150f;
            float y = 363 + (float) Math.sin(i * (.08 + frequency * .121)) * 35;
            art.line(lastX, lastY, x, y, color, 2);
            lastX = x;
            lastY = y;
        }
    }

    private void drawPressure(int color) {
        art.round(318, 352, 962, 415, 12, INK);
        art.round(331, 368, 949, 402, 7, SURFACE);
        float target = 331 + 618 * panel.target;
        art.round(target - 618 * .12f, 368, target + 618 * .12f, 402, 6, 0xFF377D65);
        for (int i = 0; i <= 20; i++) {
            float x = 331 + i * 618 / 20f;
            art.line(x, 374, x, i % 5 == 0 ? 395 : 382, 0x9091AEB5, 1);
        }
        float needle = 331 + 618 * panel.needle();
        art.line(needle, 350, needle, 418, TEXT, 3);
        art.poly(TEXT, needle - 7, 346, needle + 7, 346, needle, 358);
        art.center(panel.progress + " / 2 travas", 640, 462, 21, TEXT, art.mono);
        button("Travar", 506, 509, 774, 562, color, true, true, this::confirmPanel);
    }

    private void confirmPanel() {
        panel.confirm();
        checkPanel();
    }

    private void checkPanel() {
        if (panel.success) {
            if (match.accept(panel)) {
                if (match.phase == Match.Phase.END) outcomeCue();
                else audio.play(SUCCESS);
            }
            closePanel();
        }
    }

    private void closePanel() {
        panel = null;
        slider = -1;
    }

    private void drawCouncil() {
        Match.Council council = match.council;
        councilHeader("Conselho de bordo", council.trace == null
                ? council.caller.name + " convocou uma chamada no Rádio."
                : council.caller.name + " relatou um vestígio de " + council.trace.agent.name + " em " + council.trace.sector + ".",
            "VOTAÇÃO", AMBER);
        art.right(seconds(match.councilLimit), 1203, 116, 34, AMBER, art.mono);

        art.card(57, 177, 665, 596, BORDER);
        section("DEPOIMENTOS", 82, 210);
        int visualIndex = 0;
        for (String statement : council.statements) {
            float y = 238 + visualIndex * 36;
            String[] parts = statement.split(" · ", 2);
            if (visualIndex % 2 == 0) art.round(78, y - 14, 642, y + 18, 5, 0xFF132A34);
            art.text(parts[0], 91, y + 8, 16, AMBER, art.bold);
            art.text(parts[1], 154, y + 8, 16, TEXT, art.regular);
            visualIndex++;
        }
        if (council.flagged >= 0) {
            art.text("Você apontou " + match.agents[council.flagged].name + " como suspeito.", 88, 559, 17, PEACH, art.bold);
        } else if (match.human.active) {
            int seen = humanWitness();
            if (seen > 0) art.text("Você viu " + match.agents[seen].name + " isolar um traje.", 88, 559, 17, MINT, art.bold);
            else art.text(council.trace == null ? "Compare os relatos sobre os setores."
                : "Compare o local do vestígio com os relatos.", 88, 559, 17, SOFT, art.regular);
        } else {
            art.text("Você acompanha a votação como observador.", 88, 559, 17, SOFT, art.regular);
        }

        art.card(692, 177, 1223, 596, BORDER);
        section("PARTICIPANTES ATIVOS", 719, 210);
        int position = 0;
        for (Match.Agent agent : match.agents) {
            if (!agent.active || agent == match.human) continue;
            int candidate = agent.id;
            float x = 719 + position % 2 * 232;
            float y = 226 + position / 2 * 57;
            boolean focus = selected == candidate;
            art.round(x, y, x + 218, y + 48, 7, focus ? alpha(MINT, 42) : INK);
            art.frame(x, y, x + 218, y + 48, 7, focus ? MINT : BORDER, 1);
            art.suit(x + 29, y + 28, agent.color, .69f, 0, agent.id, false);
            art.text(agent.name, x + 57, y + 30, 21, focus ? MINT : TEXT, art.bold);
            if (council.flagged == candidate) art.disc(x + 192, y + 24, 5, PEACH);
            if (match.human.active) hits.add(new Hit(x, y, x + 218, y + 48, () -> {
                selected = candidate;
                audio.play(CLICK);
            }));
            position++;
        }
        boolean selectable = match.human.active;
        if (selectable) {
            if (selected >= 0) {
                boolean flagged = council.flagged == selected;
                button(flagged ? "Retirar suspeita" : "Apontar suspeita", 718, 468, 1169, 508, PEACH,
                    false, true, () -> match.flag(selected));
            }
            button("Abster-se", 718, 523, 904, 573, SOFT, false, true, () -> cast(Match.SKIP));
            button(selected >= 0 ? "Votar em " + match.agents[selected].name : "Selecione um traje",
                917, 523, 1196, 573, MINT, true, selected >= 0, () -> cast(selected));
        } else {
            art.text("Apuração automática quando o tempo acabar.", 719, 557, 18, SOFT, art.regular);
        }
        button("Pausa", 57, 632, 194, 681, SOFT, false, true, () -> paused = true);
    }

    private int humanWitness() {
        for (Match.Agent agent : match.agents) {
            if (agent.active && match.human.witnessed[agent.id] > 0) return agent.id;
        }
        return Match.SKIP;
    }

    private void cast(int choice) {
        if (match.vote(choice)) audio.play(SCAN);
    }

    private void councilHeader(String heading, String subtitle, String badge, int color) {
        art.badge(badge, 57, 43, color);
        art.text(heading, 54, 125, 59, TEXT, art.heavy);
        art.text(subtitle, 57, 155, 20, SOFT, art.regular);
    }

    private void drawTally() {
        Match.Council council = match.council;
        Match.Agent removed = council.removed < 0 ? null : match.agents[council.removed];
        String status = removed == null
            ? council.tie ? "Empate no Conselho. Todos os trajes ativos permanecem." : "A abstenção prevaleceu."
            : removed == match.human
                ? "Seu traje foi afastado do turno."
                : removed.name + (removed.spy ? " era o infiltrado." : " fazia parte da equipe técnica.");
        councilHeader("Resultado do Conselho", status, "APURAÇÃO", AMBER);
        art.card(57, 177, 1223, 553, BORDER);
        section("VOTOS RECEBIDOS", 83, 211);
        int visual = 0;
        for (Match.Agent agent : match.agents) {
            if (!agent.active && agent != removed) continue;
            drawTallyCell(visual++, agent.name, council.counts[agent.id], agent.color,
                agent == removed, agent.id);
        }
        drawTallyCell(visual, "Abstenções", council.abstentions, SOFT, false, -1);
        button("Continuar   →", 884, 594, 1223, 654, MINT, true, true, () -> {
            match.leaveCouncil();
            if (match.phase == Match.Phase.END) outcomeCue();
        });
    }

    private void drawTallyCell(int index, String name, int total, int color, boolean removed, int id) {
        float x = 83 + index % 3 * 374;
        float y = 229 + index / 3 * 74;
        art.round(x, y, x + 345, y + 58, 8, removed ? alpha(PEACH, 36) : INK);
        art.frame(x, y, x + 345, y + 58, 8, removed ? PEACH : BORDER, 1);
        if (id >= 0) art.suit(x + 26, y + 35, color, .75f, 0, id, false);
        else art.disc(x + 26, y + 28, 6, SOFT);
        art.text(name, x + 55, y + 36, 22, TEXT, art.bold);
        art.right(Integer.toString(total), x + 316, y + 37, 24, color, art.mono);
    }

    private boolean won() {
        return match.human.spy == match.spyWon;
    }

    private void outcomeCue() {
        audio.play(won() ? SUCCESS : LOSS);
    }

    private void drawEnd() {
        int color = won() ? MINT : PEACH;
        art.sonar(952, 348, age * .55f);
        art.card(60, 65, 655, 655, BORDER);
        art.badge("FIM DO TURNO", 99, 101, color);
        art.text(won() ? "VITÓRIA" : "DERROTA", 94, 222, 83, color, art.heavy);
        String result;
        switch (match.cause) {
            case TASKS: result = "A equipe estabilizou os seis painéis."; break;
            case VOTE: result = "O Conselho afastou o infiltrado."; break;
            case PARITY: result = "O infiltrado assumiu o controle da estação."; break;
            default: result = "A pressão crítica venceu as bombas."; break;
        }
        art.text(result, 101, 270, 23, TEXT, art.bold);
        art.line(101, 309, 620, 309, BORDER, 1);
        section("INFILTRADO REVELADO", 101, 351);
        art.suit(124, 394, match.infiltrator.color, 1.05f, 0, match.infiltrator.id, false);
        art.text(match.infiltrator.name, 151, 399, 28, TEXT, art.bold);
        art.line(101, 435, 620, 435, BORDER, 1);
        art.text("Duração  " + time(match.elapsed), 101, 480, 19, SOFT, art.regular);
        art.text("Painéis  " + match.done + " / " + CONSOLES.length, 349, 480, 19, SOFT, art.regular);
        button("Menu", 101, 545, 249, 610, SOFT, false, true, this::menu);
        button("Novo turno   →", 266, 545, 620, 610, color, true, true, this::start);
        art.suit(951, 394, match.infiltrator.color, 4f, age, match.infiltrator.id, false);
    }

    private void drawPause() {
        modal(368, 167, 912, 553, MINT);
        art.text("Turno em pausa", 413, 258, 60, TEXT, art.heavy);
        button("Retomar turno", 413, 297, 867, 359, MINT, true, true, () -> paused = false);
        button(sound ? "Som ligado" : "Sem som", 413, 380, 867, 436, SOFT, false, true, this::toggleSound);
        button("Encerrar e voltar ao menu", 413, 455, 867, 509, PEACH, false, true, this::menu);
    }

    private String seconds(float left) {
        return (int) Math.ceil(left) + " s";
    }

    private String time(float elapsed) {
        int seconds = (int) elapsed;
        return String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        int index = event.getActionIndex();
        int id = event.getPointerId(index);
        float x = (event.getX(index) - offsetX) / scale;
        float y = (event.getY(index) - offsetY) / scale;
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            if (mode == Mode.STATION && !paused && panel != null && panel.kind == Panel.Kind.TUNE
                && x >= 317 && x <= 963 && y >= 443 && y <= 493) {
                slider = id;
                tune(x);
            } else if (walkInput() && joystick < 0 && Math.hypot(x - JOY_X, y - JOY_Y) < JOY_R + 19) {
                joystick = id;
                stick(x, y);
            } else {
                boolean handled = false;
                for (int i = hits.size() - 1; i >= 0; i--) {
                    Hit hit = hits.get(i);
                    if (hit.contains(x, y)) {
                        Mode previousMode = mode;
                        Match.Phase previousPhase = match == null ? null : match.phase;
                        Panel previousPanel = panel;
                        boolean wasPaused = paused;
                        boolean wasChoosingSabotage = sabotagePicker;
                        hit.run.run();
                        if (previousMode != mode || previousPanel != panel || wasPaused != paused
                            || wasChoosingSabotage != sabotagePicker
                            || previousPhase != (match == null ? null : match.phase)) {
                            hits.clear();
                        }
                        performClick();
                        handled = true;
                        break;
                    }
                }
                if (!handled && walkInput() && joystick < 0 && walkable(x, y)) {
                    match.walkTo(new Point(x, y));
                }
            }
            invalidate();
        } else if (action == MotionEvent.ACTION_MOVE) {
            int movement = event.findPointerIndex(joystick);
            if (movement >= 0) stick((event.getX(movement) - offsetX) / scale, (event.getY(movement) - offsetY) / scale);
            int adjustment = event.findPointerIndex(slider);
            if (adjustment >= 0) tune((event.getX(adjustment) - offsetX) / scale);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
            if (id == joystick) {
                joystick = -1;
                inputX = inputY = 0;
            }
            if (id == slider) slider = -1;
        } else if (action == MotionEvent.ACTION_CANCEL) {
            resetInput();
        }
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private boolean walkInput() {
        return mode == Mode.STATION && !paused && match.phase == Match.Phase.RUN && panel == null && !sabotagePicker;
    }

    private void stick(float x, float y) {
        float dx = x - JOY_X, dy = y - JOY_Y;
        float distance = (float) Math.hypot(dx, dy);
        float norm = Math.max(39, distance);
        inputX = distance < 5 ? 0 : dx / norm;
        inputY = distance < 5 ? 0 : dy / norm;
    }

    private void tune(float x) {
        if (panel != null) panel.slider = Math.max(0, Math.min(1, (x - 339) / 602));
    }

    private void resetInput() {
        joystick = slider = -1;
        inputX = inputY = 0;
        left = right = up = down = false;
    }

    @Override
    public boolean onKeyDown(int key, KeyEvent event) {
        return (walkInput() && keyboard(key, true)) || super.onKeyDown(key, event);
    }

    @Override
    public boolean onKeyUp(int key, KeyEvent event) {
        return keyboard(key, false) || super.onKeyUp(key, event);
    }

    private boolean keyboard(int key, boolean pressed) {
        switch (key) {
            case KeyEvent.KEYCODE_A:
            case KeyEvent.KEYCODE_DPAD_LEFT: left = pressed; return true;
            case KeyEvent.KEYCODE_D:
            case KeyEvent.KEYCODE_DPAD_RIGHT: right = pressed; return true;
            case KeyEvent.KEYCODE_W:
            case KeyEvent.KEYCODE_DPAD_UP: up = pressed; return true;
            case KeyEvent.KEYCODE_S:
            case KeyEvent.KEYCODE_DPAD_DOWN: down = pressed; return true;
            default: return false;
        }
    }
}
