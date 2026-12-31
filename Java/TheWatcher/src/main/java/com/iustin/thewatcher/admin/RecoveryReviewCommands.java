package com.iustin.thewatcher.admin;

import com.iustin.thewatcher.persistence.RecoveryJournalData;
import com.iustin.thewatcher.persistence.RecoveryService;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * OP4 in-game Recovery Review interface.
 *
 * The interface is deliberately command-backed: every clickable action is re-authorized
 * and revalidated on the logical server at execution time.
 */
@Mod.EventBusSubscriber(
        modid = "the_watcher",
        bus = Mod.EventBusSubscriber.Bus.FORGE
)
public final class RecoveryReviewCommands {
    private static final int PAGE_SIZE = 8;
    private static final String ROOT = "/watcher recovery";

    private RecoveryReviewCommands() {
        throw new IllegalStateException("Utility class");
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("watcher")
                .requires(source -> source.hasPermission(AdminPermissionPolicy.REQUIRED_PERMISSION_LEVEL))
                .then(Commands.literal("recovery")
                        .executes(context -> showReview(context, 0))
                        .then(Commands.argument("page", IntegerArgumentType.integer(0, 100000))
                                .executes(context -> showReview(
                                        context,
                                        IntegerArgumentType.getInteger(context, "page")
                                )))
                        .then(Commands.literal("block")
                                .then(Commands.argument("entry", StringArgumentType.word())
                                        .then(Commands.literal("undo")
                                                .executes(context -> blockAction(context, "undo")))
                                        .then(Commands.literal("restore")
                                                .executes(context -> blockAction(context, "restore")))
                                        .then(Commands.literal("preserve")
                                                .executes(context -> blockAction(context, "preserve")))))
                        .then(Commands.literal("gamemode")
                                .then(Commands.argument("player", StringArgumentType.word())
                                        .then(Commands.literal("restore")
                                                .executes(context -> gameModeAction(context, "restore")))
                                        .then(Commands.literal("restore_original")
                                                .executes(context -> gameModeAction(context, "restore_original")))
                                        .then(Commands.literal("preserve")
                                                .executes(context -> gameModeAction(context, "preserve")))))));
    }

    private static int showReview(CommandContext<CommandSourceStack> context, int page)
            throws CommandSyntaxException {
        ServerPlayer actor = context.getSource().getPlayerOrException();
        MinecraftServer server = actor.serverLevel().getServer();
        List<ReviewLine> lines = collectLines(actor, server);
        int pageCount = Math.max(1, (lines.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int safePage = Math.min(page, pageCount - 1);
        int start = safePage * PAGE_SIZE;
        int end = Math.min(lines.size(), start + PAGE_SIZE);

        context.getSource().sendSuccess(
                () -> Component.literal("══ THE WATCHER · RECOVERY REVIEW ══")
                        .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                false
        );
        context.getSource().sendSuccess(
                () -> Component.literal("OP4 · " + countEntries(lines, true) + " block mutations · "
                        + countEntries(lines, false) + " GameMode records · Page "
                        + (safePage + 1) + "/" + pageCount)
                        .withStyle(ChatFormatting.GRAY),
                false
        );

        if (lines.isEmpty()) {
            context.getSource().sendSuccess(
                    () -> Component.literal("No active recovery records or unresolved conflicts.")
                            .withStyle(ChatFormatting.GREEN),
                    false
            );
        } else {
            for (int index = start; index < end; index++) {
                Component line = lines.get(index).component();
                context.getSource().sendSuccess(() -> line, false);
            }
        }

        MutableComponent navigation = Component.empty();
        if (safePage > 0) {
            navigation.append(actionButton("« PREVIOUS", ROOT + " " + (safePage - 1), "Open previous page."));
        }
        if (safePage > 0 && safePage + 1 < pageCount) {
            navigation.append(Component.literal("  ·  ").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (safePage + 1 < pageCount) {
            navigation.append(actionButton("NEXT »", ROOT + " " + (safePage + 1), "Open next page."));
        }
        if (!navigation.getString().isBlank()) {
            context.getSource().sendSuccess(() -> navigation, false);
        }
        context.getSource().sendSuccess(
                () -> Component.literal("Actions are rechecked server-side. Restore Original overwrites the current value only after your explicit OP4 action.")
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC),
                false
        );
        return 1;
    }

    private static List<ReviewLine> collectLines(ServerPlayer actor, MinecraftServer server) {
        List<ReviewLine> lines = new ArrayList<>();
        for (RecoveryJournalData.BlockMutationEntry entry : RecoveryService.listBlockMutations(actor)) {
            String id = entry.id().toString();
            String state = entry.conflict() ? "CONFLICT" : entry.recoveryPending() ? "RECOVERY PENDING" : "ACTIVE";
            MutableComponent line = Component.literal("[BLOCK] ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(state).withStyle(
                            entry.conflict() ? ChatFormatting.RED : ChatFormatting.YELLOW
                    ))
                    .append(Component.literal(" " + entry.dimension() + " @ "
                            + entry.position().getX() + ", " + entry.position().getY() + ", "
                            + entry.position().getZ() + " · " + shortId(id))
                            .withStyle(ChatFormatting.GRAY));
            if (entry.conflict()) {
                line.append(Component.literal("  "))
                        .append(actionButton("[RESTORE ORIGINAL]", ROOT + " block " + id + " restore",
                                "Explicitly restore the journal's original block state."))
                        .append(Component.literal("  "))
                        .append(actionButton("[PRESERVE EXTERNAL]", ROOT + " block " + id + " preserve",
                                "Keep the current external block and clear this conflict."));
            } else {
                line.append(Component.literal("  "))
                        .append(actionButton("[UNDO]", ROOT + " block " + id + " undo",
                                "Undo only if the live block still equals the mod-applied state."));
            }
            lines.add(new ReviewLine("B:" + id, line, true));
        }

        for (RecoveryJournalData.GameModeEntry entry : RecoveryService.listGameModeMutations(actor)) {
            String id = entry.playerId().toString();
            ServerPlayer target = server.getPlayerList().getPlayer(entry.playerId());
            String playerLabel = target == null ? shortId(id) + " (offline)" : target.getGameProfile().getName();
            String state = entry.conflict() ? "CONFLICT" : entry.recoveryPending() ? "RECOVERY PENDING" : "ACTIVE";
            MutableComponent line = Component.literal("[GAMEMODE] ").withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(state).withStyle(
                            entry.conflict() ? ChatFormatting.RED : ChatFormatting.YELLOW
                    ))
                    .append(Component.literal(" " + playerLabel + " · "
                            + entry.original().getName() + " → " + entry.applied().getName())
                            .withStyle(ChatFormatting.GRAY));
            if (entry.conflict()) {
                if (target != null) {
                    line.append(Component.literal("  "))
                            .append(actionButton("[RESTORE ORIGINAL]", ROOT + " gamemode " + id + " restore_original",
                                    "Set the online player back to the original GameMode."))
                            .append(Component.literal("  "));
                } else {
                    line.append(Component.literal("  [RESTORE ORIGINAL: PLAYER OFFLINE]")
                            .withStyle(ChatFormatting.DARK_GRAY));
                    line.append(Component.literal("  "));
                }
                line.append(actionButton("[PRESERVE EXTERNAL]", ROOT + " gamemode " + id + " preserve",
                        "Keep the external GameMode and clear the conflict, even while the player is offline."));
            } else if (target != null) {
                line.append(Component.literal("  "))
                        .append(actionButton("[RESTORE]", ROOT + " gamemode " + id + " restore",
                                "Restore the original GameMode if the current mode is still mod-owned."));
            } else {
                line.append(Component.literal("  [RESTORE ON LOGIN]").withStyle(ChatFormatting.DARK_GRAY));
            }
            lines.add(new ReviewLine("G:" + id, line, false));
        }

        lines.sort(Comparator.comparing(ReviewLine::sortKey));
        return List.copyOf(lines);
    }

    private static int countEntries(List<ReviewLine> lines, boolean blocks) {
        return (int) lines.stream().filter(line -> line.block() == blocks).count();
    }

    private static int blockAction(CommandContext<CommandSourceStack> context, String action)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer actor = context.getSource().getPlayerOrException();
        UUID id = parseId(context, "entry");
        boolean success = switch (action) {
            case "undo" -> RecoveryService.undoBlockMutation(actor, id);
            case "restore" -> RecoveryService.resolveBlockConflict(actor, id, true);
            case "preserve" -> RecoveryService.resolveBlockConflict(actor, id, false);
            default -> false;
        };
        context.getSource().sendSuccess(
                () -> Component.literal(success ? "Recovery action completed." : "Action refused: record changed, is unavailable, or requires another state.")
                        .withStyle(success ? ChatFormatting.GREEN : ChatFormatting.RED),
                false
        );
        return showReview(context, 0);
    }

    private static int gameModeAction(CommandContext<CommandSourceStack> context, String action)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer actor = context.getSource().getPlayerOrException();
        UUID playerId = parseId(context, "player");
        MinecraftServer server = actor.serverLevel().getServer();
        ServerPlayer target = server.getPlayerList().getPlayer(playerId);
        boolean success;
        switch (action) {
            case "restore" -> success = target != null && RecoveryService.restoreGameMode(target);
            case "restore_original" -> success = RecoveryService.resolveGameModeConflict(actor, playerId, true);
            case "preserve" -> success = RecoveryService.resolveGameModeConflict(actor, playerId, false);
            default -> success = false;
        }
        boolean result = success;
        context.getSource().sendSuccess(
                () -> Component.literal(result ? "GameMode recovery action completed." : "Action refused: player may be offline or the journal record changed.")
                        .withStyle(result ? ChatFormatting.GREEN : ChatFormatting.RED),
                false
        );
        return showReview(context, 0);
    }

    private static UUID parseId(CommandContext<CommandSourceStack> context, String argument)
            throws CommandSyntaxException {
        try {
            return UUID.fromString(StringArgumentType.getString(context, argument));
        } catch (IllegalArgumentException exception) {
            throw new SimpleCommandExceptionType(Component.literal("Invalid recovery journal UUID.")).create();
        }
    }

    private static Component actionButton(String label, String command, String hover) {
        return Component.literal(label).withStyle(style -> style
                .withColor(ChatFormatting.GREEN)
                .withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(
                        HoverEvent.Action.SHOW_TEXT,
                        Component.literal(hover)
                )));
    }

    private static String shortId(String id) {
        return id.substring(0, Math.min(8, id.length()));
    }

    private record ReviewLine(String sortKey, Component component, boolean block) {
    }
}
