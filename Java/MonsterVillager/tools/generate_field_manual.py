from pathlib import Path
import json
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "src/main/java/com/horror/monstervillager"
CLIENT = JAVA / "client"
RES = ROOT / "src/main/resources"

CLIENT.mkdir(parents=True, exist_ok=True)

# Register the Field Manual independently from the Cursed Command Block.
mod_file = JAVA / "MonsterMod.java"
source = mod_file.read_text(encoding="utf-8")
if 'ITEMS.register("field_manual"' not in source:
    marker = "public static final RegistryObject<Item> CURSED"
    start = source.find(marker)
    if start < 0:
        raise RuntimeError("Could not locate the existing CURSED item registration.")
    end = source.find(";", start)
    if end < 0:
        raise RuntimeError("Malformed CURSED item registration; refusing to rewrite MonsterMod.java.")
    source = source[:end + 1] + '''
              public static final RegistryObject<Item> FIELD_MANUAL = ITEMS.register("field_manual",
                      () -> new ManualItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
''' + source[end + 1:]

old_tab_registration = "if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(CURSED);"
new_tab_registration = "if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) { e.accept(CURSED); e.accept(FIELD_MANUAL); }"
if old_tab_registration in source:
    source = source.replace(old_tab_registration, new_tab_registration, 1)
elif "e.accept(FIELD_MANUAL)" not in source:
    raise RuntimeError("Could not locate the Tools & Utilities creative-tab registration.")
mod_file.write_text(source, encoding="utf-8")

(JAVA / "ManualItem.java").write_text(r'''package com.horror.monstervillager;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.DistExecutor;

public final class ManualItem extends Item {
    public ManualItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.horror.monstervillager.client.ManualClient.open());
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
''', encoding="utf-8")

(CLIENT / "ManualClient.java").write_text(r'''package com.horror.monstervillager.client;

import net.minecraft.client.Minecraft;

public final class ManualClient {
    private ManualClient() { }

    public static void open() {
        Minecraft.getInstance().setScreen(new ManualScreen());
    }
}
''', encoding="utf-8")

(CLIENT / "ManualScreen.java").write_text(r'''package com.horror.monstervillager.client;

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
''', encoding="utf-8")

(JAVA / "ManualGrant.java").write_text(r'''package com.horror.monstervillager;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MonsterMod.ID)
public final class ManualGrant {
    private static final String RECEIVED = "monstervillager_field_manual_received";

    private ManualGrant() { }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        CompoundTag root = player.getPersistentData();
        CompoundTag persistent = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (persistent.getBoolean(RECEIVED)) {
            return;
        }

        ItemStack manual = new ItemStack(MonsterMod.FIELD_MANUAL.get());
        if (!player.getInventory().add(manual)) {
            player.drop(manual, false);
        }

        persistent.putBoolean(RECEIVED, true);
        root.put(Player.PERSISTED_NBT_TAG, persistent);
    }
}
''', encoding="utf-8")

# Register the manual's inventory model.
manualModel = RES / "assets/monstervillager/models/item/field_manual.json"
manualModel.parent.mkdir(parents=True, exist_ok=True)
manualModel.write_text(json.dumps({
    "parent": "minecraft:item/generated",
    "textures": {"layer0": "monstervillager:item/field_manual"}
}, indent=2) + "\n", encoding="utf-8")

# Localized item name.
for locale in ("en_us", "ro_ro"):
    langFile = RES / f"assets/monstervillager/lang/{locale}.json"
    lang = json.loads(langFile.read_text(encoding="utf-8"))
    lang["item.monstervillager.field_manual"] = (
        "Monster Villager Field Manual" if locale == "en_us" else "Manualul Monster Villager"
    )
    langFile.write_text(json.dumps(lang, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

# Generate the manual item icon.
itemTextures = RES / "assets/monstervillager/textures/item"
itemTextures.mkdir(parents=True, exist_ok=True)
manualIcon = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
iconDraw = ImageDraw.Draw(manualIcon)
iconDraw.polygon([(3, 1), (8, 3), (13, 1), (13, 14), (8, 12), (3, 14)],
                 fill=(63, 35, 75, 255), outline=(190, 130, 205, 255))
iconDraw.line((8, 3, 8, 12), fill=(225, 190, 120, 255), width=1)
iconDraw.rectangle((4, 4, 6, 5), fill=(230, 215, 180, 255))
iconDraw.rectangle((9, 4, 12, 5), fill=(230, 215, 180, 255))
iconDraw.line((4, 8, 7, 8), fill=(220, 205, 175, 255), width=1)
iconDraw.line((9, 8, 12, 8), fill=(220, 205, 175, 255), width=1)
iconDraw.point((8, 10), fill=(220, 35, 55, 255))
manualIcon.save(itemTextures / "field_manual.png")

# Dossier portrait for the Stalker.
gui = RES / "assets/monstervillager/textures/gui"
gui.mkdir(parents=True, exist_ok=True)
portrait = Image.new("RGBA", (112, 112), (15, 8, 20, 255))
draw = ImageDraw.Draw(portrait)
draw.rectangle((20, 12, 92, 100), fill=(52, 34, 32, 255))
draw.rectangle((30, 18, 82, 70), fill=(116, 91, 79, 255))
draw.polygon([(30, 18), (38, 5), (74, 5), (82, 18)], fill=(77, 48, 39, 255))
draw.rectangle((36, 38, 50, 54), fill=(255, 25, 25, 255))
draw.rectangle((62, 38, 76, 54), fill=(255, 25, 25, 255))
draw.rectangle((40, 42, 46, 50), fill=(8, 0, 0, 255))
draw.rectangle((66, 42, 72, 50), fill=(8, 0, 0, 255))
draw.rectangle((45, 62, 68, 70), fill=(22, 0, 0, 255))
for x in range(47, 68, 5):
    draw.rectangle((x, 62, x + 2, 68), fill=(230, 220, 196, 255))
draw.rectangle((18, 72, 94, 105), fill=(42, 25, 25, 255))
draw.line((26, 80, 10, 104), fill=(130, 8, 18, 255), width=5)
draw.line((86, 80, 103, 103), fill=(130, 8, 18, 255), width=5)
draw.rectangle((2, 2, 109, 109), outline=(154, 45, 177, 255), width=3)
portrait.save(gui / "manual_stalker.png")

# Companion dossier illustration; intentionally unrelated to world generation.
companion = Image.new("RGBA", (112, 112), (12, 8, 20, 255))
draw = ImageDraw.Draw(companion)
draw.rounded_rectangle((8, 8, 104, 104), radius=8, fill=(31, 18, 42, 255),
                       outline=(154, 45, 177, 255), width=3)
draw.rectangle((18, 20, 94, 36), fill=(66, 36, 78, 255))
draw.rectangle((23, 25, 89, 31), fill=(210, 170, 230, 255))
for index, labelColor in enumerate(((95, 190, 130, 255), (90, 145, 220, 255), (210, 150, 70, 255))):
    y = 45 + index * 17
    draw.rounded_rectangle((18, y, 94, y + 12), radius=3, fill=(49, 34, 58, 255),
                           outline=labelColor, width=2)
    draw.rectangle((25, y + 4, 31, y + 8), fill=labelColor)
    draw.line((39, y + 6, 83, y + 6), fill=(210, 195, 220, 255), width=2)
companion.save(gui / "manual_companion.png")

print("Generated the Monster Villager Field Manual; no structure or world-generation content is produced.")
