package com.horror.monstervillager.client;

import com.horror.monstervillager.Net;
import com.horror.monstervillager.StalkerEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.List;

/** Panoul blestemat: comenzi, actiuni si tinte. */
public class CommandScreen extends Screen {
    private static final int W = 320, H = 232, ROWS = 6;
    private static final List<String> HISTORY = new ArrayList<>();
    private static int tab;

    private final Net.OpenMsg state;
    private int mode;
    private boolean guardian;
    private boolean confirmRelease;
    private int left, top, scroll, history;
    private String draft = "", filter = "";
    private EditBox command;
    /** Tintele bifate (id-uri de entitati). */
    private final Set<Integer> selected = new LinkedHashSet<>();

    public CommandScreen(Net.OpenMsg state) {
        super(Component.literal("Panoul Blestemat"));
        this.state = state;
        this.mode = state.mode();
        this.guardian = state.guardian();
        this.history = HISTORY.size();
    }

    @Override              public boolean isPauseScreen() { return false; }

    private void send(Net.Action action, String arg, int target) {
        Net.CHANNEL.sendToServer(new Net.ActionMsg(action, state.monster(), arg, target));
    }

    private Button button(String label, int x, int y, int w, Runnable run) {
        return addRenderableWidget(Button.builder(Component.literal(label), b -> run.run()).bounds(x, y, w, 20).build());
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(2, (height - H) / 2);
        command = null;
        String[] tabs = {"Comenzi", "Actiuni", "Tinte", "Dialog", "Animatii"};
        for (int i = 0; i < tabs.length; i++) {
            int index = i;
            Button b = button(tabs[i], left + 8 + i * 61, top + 30, 60, () -> {
                tab = index;
                scroll = 0;
                confirmRelease = false;
                rebuildWidgets();
            });
            b.active = tab != i;
        }
        if (tab == 0) commandTab();
        else if (tab == 1) actionTab();
        else if (tab == 2) targetTab();
        else if (tab == 3) talkTab();
        else emoteTab();
    }

    private void talkTab() {
        String[] names = {"Salut", "Gluma", "Poveste", "Groaza", "Compliment", "Sfat", "Filozofie", "Foame"};
        for (int i = 0; i < names.length; i++) {
            String id = String.valueOf(i);
            button(names[i], left + 8 + (i % 4) * 77, top + 60 + (i / 4) * 22, 74, () -> send(Net.Action.TALK, id, 0));
        }
    }

    private void emoteTab() {
        String[] names = {"Dans", "Sarituri", "Plecaciune", "Refuz", "Furie", "Levitatie",
                "Vartej", "Salt", "Leganat", "Tremurat", "Turtit", "Intins"};
        for (int i = 0; i < names.length; i++) {
            String id = String.valueOf(i + 1);
            button(names[i], left + 8 + (i % 3) * 102, top + 60 + (i / 3) * 24, 100, () -> {
                send(Net.Action.EMOTE, id, 0);
                onClose();
            });
        }
    }

    private void commandTab() {
        command = new EditBox(font, left + 9, top + 56, 236, 18, Component.literal("Comanda"));
        command.setMaxLength(32000);
        command.setValue(draft);
        command.setHint(Component.literal("orice comanda, ex: give @s elytra"));
        command.setResponder(s -> draft = s);
        addRenderableWidget(command);
        setInitialFocus(command);
        button("Executa", left + 250, top + 55, 62, this::run);

        String[][] quick = {
                {"Zi", "time set day"}, {"Noapte", "time set night"}, {"Senin", "weather clear"}, {"Furtuna", "weather thunder"},
                {"Vindeca", "effect give @s minecraft:instant_health 1 10"}, {"Creativ", "gamemode creative"},
                {"Survival", "gamemode survival"}, {"Unde e sat?", "locate structure #minecraft:village"}
        };
        for (int i = 0; i < quick.length; i++) {
            String cmd = quick[i][1];
            button(quick[i][0], left + 8 + (i % 4) * 77, top + 80 + (i / 4) * 22, 74, () -> send(Net.Action.COMMAND, cmd, 0));
        }
    }

    private void run() {
        String text = draft.trim();
        if (text.isEmpty()) return;
        send(Net.Action.COMMAND, text, 0);
        HISTORY.remove(text);
        HISTORY.add(text);
        history = HISTORY.size();
        command.setValue("");
    }

    private void actionTab() {
        String[] modes = {"Urmeaza-ma", "Stai aici", "Pazeste-ma"};
        for (int i = 0; i < 3; i++) {
            int index = i;
            Button b = button(modes[i], left + 8 + i * 102, top + 62, 100, () -> {
                mode = index;
                send(Net.Action.MODE, String.valueOf(index), 0);
                rebuildWidgets();
            });
            b.active = mode != i;
        }
        button(guardian ? "Forma de satean" : "Forma de Gardian", left + 8, top + 90, 151, () -> {
            guardian = !guardian;
            send(Net.Action.TRANSFORM, "", 0);
            onClose();
        });
        button("Vino la mine", left + 161, top + 90, 151, () -> send(Net.Action.CALL, "", 0));
        button("Adu-mi ceva rar", left + 8, top + 118, 151, () -> {
            send(Net.Action.GIFT, "", 0);
            onClose();
        });
        button("STOP (anuleaza tintele)", left + 161, top + 118, 151, () -> send(Net.Action.STOP, "", 0));
        button(confirmRelease ? "SIGUR? Apasa iar ca sa renunti" : "Renunta la el", left + 60, top + 154, 200, () -> {
            if (confirmRelease) {
                send(Net.Action.RELEASE, "", 0);
                onClose();
            } else {
                confirmRelease = true;
                rebuildWidgets();
            }
        });
    }

    private List<LivingEntity> targets() {
        List<LivingEntity> out = new ArrayList<>();
        if (minecraft == null || minecraft.level == null || minecraft.player == null) return out;
        String f = filter.toLowerCase();
        for (Entity e : minecraft.level.entitiesForRendering()) {
            if (e instanceof LivingEntity living && !(e instanceof ArmorStand)
                    && !(e instanceof StalkerEntity st && (st.getUUID().equals(state.monster()) || st.isOwner(minecraft.player)))
                    && e != minecraft.player && living.isAlive() && !living.isSpectator()
                    && e.distanceTo(minecraft.player) < 48 && e.getName().getString().toLowerCase().contains(f)) {
                out.add(living);
            }
        }
        out.sort(Comparator.comparingDouble(e -> e.distanceToSqr(minecraft.player)));
        return out;
    }

    private void targetTab() {
        EditBox search = new EditBox(font, left + 9, top + 56, 164, 18, Component.literal("Cauta"));
        search.setValue(filter);
        search.setHint(Component.literal("cauta dupa nume..."));
        search.setResponder(s -> {
            if (!s.equals(filter)) {
                filter = s;
                scroll = 0;
                rebuildWidgets();
            }
        });
        addRenderableWidget(search);
        setInitialFocus(search);
        button("Toti (16x16)", left + 178, top + 55, 134, () -> {
            send(Net.Action.KILL_HOSTILES, "", 0);
            onClose();
        });
        List<LivingEntity> all = targets();
        scroll = Math.max(0, Math.min(scroll, all.size() - ROWS));
        for (int i = 0; i < ROWS && i + scroll < all.size(); i++) {
            LivingEntity e = all.get(i + scroll);
            String label = e.getName().getString() + "  (" + (int) e.distanceTo(minecraft.player) + "m, "
                    + (int) Math.ceil(e.getHealth()) + " HP)";
            int id = e.getId();
            String mark = selected.contains(id) ? "[X] " : "[  ] ";
            button(mark + label, left + 30, top + 80 + i * 20, 260, () -> {
                if (!selected.remove(id) && selected.size() < 30) selected.add(id);
                rebuildWidgets();
            });
        }
        Button ok = button("OK - atac (" + selected.size() + ")", left + 8, top + 201, 200, () -> {
            StringBuilder ids = new StringBuilder();
            for (int id : selected) ids.append(id).append(',');
            send(Net.Action.KILL_MANY, ids.toString(), 0);
            onClose();
        });
        ok.active = !selected.isEmpty();
        button("Goleste", left + 212, top + 201, 100, () -> { selected.clear(); rebuildWidgets(); });
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        if (tab == 2) {
            scroll -= (int) Math.signum(delta);
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(x, y, delta);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (tab == 0 && command != null && command.isFocused()) {
            if (key == 257 || key == 335) {
                run();
                return true;
            }
            if ((key == 265 || key == 264) && !HISTORY.isEmpty()) {
                history = Math.max(0, Math.min(HISTORY.size(), history + (key == 265 ? -1 : 1)));
                command.setValue(history < HISTORY.size() ? HISTORY.get(history) : "");
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void tick() {
        if (command != null) command.tick();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, 0xFF8B1FD6);
        g.fill(left, top, left + W, top + H, 0xF0100814);
        g.fill(left, top, left + W, top + 27, 0xFF26092F);
        g.drawCenteredString(font, "\u2620 PANOUL BLESTEMAT \u2620", left + W / 2, top + 5, 0xFF5555);
        String modeName = mode == 1 ? "stai" : mode == 2 ? "paza" : "urmeaza";
        g.drawCenteredString(font, state.info() + " | " + (guardian ? "Gardian" : "Satean") + " | " + modeName
                + (state.busy() ? " | ocupat" : ""), left + W / 2, top + 16, 0xAAAAAA);
        if (tab == 0) {
            drawLog(g, top + 128, top + H - 6);
        } else if (tab == 3) {
            drawLog(g, top + 108, top + H - 6);
        } else if (tab == 1) {
            g.drawCenteredString(font, "G = panou   |   Shift + click dreapta = panou", left + W / 2, top + 182, 0x9977BB);
            g.drawCenteredString(font, "Zbor: WASD, Space sus, Z jos, Ctrl turbo", left + W / 2, top + 194, 0x9977BB);
            g.drawCenteredString(font, "Chat: !vino  !stai  !omoara zombie  !give @s apple", left + W / 2, top + 206, 0x9977BB);
        } else {
            if (tab == 2) g.drawCenteredString(font, "Bifeaza victimele, apoi OK (rotita = lista)", left + W / 2, top + H - 11, 0x888888);
        }
        super.render(g, mouseX, mouseY, partial);
    }

    private void drawLog(GuiGraphics g, int from, int to) {
        g.fill(left + 8, from, left + W - 8, to, 0xFF000000);
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (Component c : ClientHooks.LOG) lines.addAll(font.split(c, W - 26));
        int fit = (to - from - 6) / 10;
        if (lines.isEmpty()) {
            g.drawString(font, "Spune-mi ce comanda sa fac, stapane...", left + 12, from + 4, 0x6A5A78);
            return;
        }
        int start = Math.max(0, lines.size() - fit);
        for (int i = start; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), left + 12, from + 4 + (i - start) * 10, 0xDDDDDD);
        }
    }
}
