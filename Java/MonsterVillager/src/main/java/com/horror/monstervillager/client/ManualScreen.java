package com.horror.monstervillager.client;

import com.horror.monstervillager.MonsterMod;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public final class ManualScreen extends Screen {
    private static final ResourceLocation STALKER =
            new ResourceLocation(MonsterMod.ID, "textures/gui/manual_stalker.png");
    private static final ResourceLocation COMPANION =
            new ResourceLocation(MonsterMod.ID, "textures/gui/manual_companion.png");

    private static final String[] TITLES = {
            "FIELD MANUAL // CLASSIFIED",
            "SUBJECT: THE STALKER",
            "BEHAVIOUR & ENCOUNTERS",
            "TAMING & TRUST",
            "THE COMPANION PANEL"
    };

    private static final String[] PAGES = {
            "This is the field guide for Monster Villager. It documents the Stalker, its threat behaviour, taming, and the companion interface. It does not describe any world-generation structure.\n\nRIGHT-CLICK the manual to open it. Use PREVIOUS / NEXT or the mouse wheel to browse. The manual stays in your inventory and can be opened again at any time.",
            "The Stalker can resemble an ordinary villager. Its appearance alone is not proof that it is harmless. Watch its movement, sounds, and behaviour, and keep an escape route available. Treat an unknown Stalker as hostile until the game clearly establishes otherwise.\n\nDo not approach unprepared. Carry suitable armour, food, and defensive equipment before investigating suspicious activity.",
            "A Stalker encounter can use cinematic phases such as approach, grab, slam, struggle, and devour. During some sequences, player movement is intentionally restricted while the animation plays. Allow the encounter sequence to finish rather than attempting to bypass it through disconnects or dimension changes.\n\nA direct main-hand sword hit can trigger the weapon response of an untamed Stalker. A tamed Stalker follows different owner-aware behaviour.",
            "The Cursed Command Block is a separate mod item. Its crafting recipe uses four Totems of Undying around one vanilla Command Block. This manual does not claim that a dungeon or generated structure supplies those ingredients; access to Command Blocks depends on the world's rules and permissions.\n\nTaming changes how the Stalker recognises and responds to its owner. Keep your companion safe and remember that other untamed Stalkers remain threats.",
            "The companion panel provides owner-facing controls for commands and available companion actions. Use FOLLOW when travelling, STAY when you need the companion to hold position, and GUARD when it should protect an area. Some actions may be unavailable while the Stalker is busy with another sequence.\n\nThe server validates companion actions. The interface is not permission to control another player's creature. Guardian movement and other state changes are synchronised with the server."
    };

    private int page;

    public ManualScreen() {
        super(Component.literal("Monster Villager Field Manual"));
    }

    @Override
    protected void init() {
        int y = this.height - 34;
        addRenderableWidget(Button.builder(Component.literal("< PREVIOUS"), button -> {
            page = Math.max(0, page - 1);
        }).bounds(this.width / 2 - 154, y, 100, 20).build());

        addRenderableWidget(Button.builder(Component.literal("NEXT >"), button -> {
            page = Math.min(PAGES.length - 1, page + 1);
        }).bounds(this.width / 2 - 50, y, 100, 20).build());

        addRenderableWidget(Button.builder(Component.literal("CLOSE"), button -> onClose())
                .bounds(this.width / 2 + 54, y, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);

        int left = Math.max(8, (width - 360) / 2);
        int top = Math.max(8, (height - 238) / 2);
        int right = Math.min(width - 8, left + 360);
        int bottom = Math.min(height - 8, top + 238);

        graphics.fill(left - 3, top - 3, right + 3, bottom + 3, 0xFF8A28A8);
        graphics.fill(left, top, right, bottom, 0xF00B0712);
        graphics.fill(left, top, right, top + 28, 0xFF24102E);
        graphics.drawString(font, TITLES[page], left + 10, top + 9, 0xFFFFD6FF, false);
        graphics.drawString(font, String.format("%02d / %02d", page + 1, PAGES.length),
                right - 58, top + 9, 0xFFB88AC8, false);

        boolean imagePage = page == 1 || page == 4;
        int textWidth = imagePage ? 220 : right - left - 22;
        int textX = left + 11;
        int textY = top + 42;
        List<net.minecraft.util.FormattedCharSequence> lines =
                font.split(Component.literal(PAGES[page]), textWidth);
        int lineLimit = Math.max(1, (bottom - textY - 12) / 11);
        for (int i = 0; i < Math.min(lines.size(), lineLimit); i++) {
            graphics.drawString(font, lines.get(i), textX, textY + i * 11, 0xFFE7DDEB, false);
        }

        if (imagePage) {
            ResourceLocation image = page == 1 ? STALKER : COMPANION;
            int imageX = right - 124;
            int imageY = top + 48;
            graphics.fill(imageX - 3, imageY - 3, imageX + 115, imageY + 115, 0xFF56315F);
            graphics.blit(image, imageX, imageY, 0, 0, 112, 112, 112, 112);
            graphics.drawCenteredString(font, page == 1 ? "SUBJECT PROFILE" : "OWNER INTERFACE",
                    imageX + 56, imageY + 118, 0xFFD8B8E8);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        page = Math.max(0, Math.min(PAGES.length - 1, page + (delta < 0 ? 1 : -1)));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

