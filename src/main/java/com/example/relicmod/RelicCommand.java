package com.example.relicmod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import net.minecraft.item.Item;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.*;
import java.util.concurrent.CompletableFuture;

public class RelicCommand {

    private static final List<String> AVAILABLE_RELICS = Arrays.asList(
            "void", "shadow"
    );

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(CommandManager.literal("relic")
                    .requires(source -> source.getPermissions().hasPermission(new Permission.Level(PermissionLevel.GAMEMASTERS)))
                    .then(CommandManager.literal("set")
                            .then(CommandManager.argument("player", StringArgumentType.word())
                                    .suggests(RelicCommand::suggestPlayers)
                                    .then(CommandManager.argument("relic", StringArgumentType.word())
                                            .suggests(RelicCommand::suggestRelics)
                                            .executes(RelicCommand::setRelic))))
                    .then(CommandManager.literal("random")
                            .executes(RelicCommand::randomRelic))
                    .then(CommandManager.literal("list")
                            .executes(RelicCommand::listRelics)));
        });
    }

    private static int setRelic(CommandContext<ServerCommandSource> ctx) {
        String playerName = StringArgumentType.getString(ctx, "player");
        String relicName = StringArgumentType.getString(ctx, "relic");

        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity target = source.getServer().getPlayerManager().getPlayer(playerName);

        if (target == null) {
            source.sendError(Text.literal("Jogador não encontrado: " + playerName));
            return 0;
        }

        Item relicItem = getRelicByName(relicName);
        if (relicItem == null) {
            source.sendError(Text.literal("Relíquia inválida: " + relicName));
            return 0;
        }

        RelicData.changeRelic(target, (RelicItem) relicItem);
        source.sendFeedback(() -> Text.literal("Relíquia de " + playerName + " definida para " + relicName), true);

        return 1;
    }

    private static int randomRelic(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();

        if (player == null) {
            source.sendError(Text.literal("Apenas jogadores podem usar este comando."));
            return 0;
        }

        Random random = new Random();
        String relicName = AVAILABLE_RELICS.get(random.nextInt(AVAILABLE_RELICS.size()));
        Item relicItem = getRelicByName(relicName);

        RelicData.changeRelic(player, (RelicItem) relicItem);
        source.sendFeedback(() -> Text.literal("Sua relíquia foi trocada para: " + relicName), true);

        return 1;
    }

    private static int listRelics(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        StringBuilder sb = new StringBuilder("Relíquias disponíveis: ");
        sb.append(String.join(", ", AVAILABLE_RELICS));
        source.sendFeedback(() -> Text.literal(sb.toString()), false);
        return 1;
    }

    private static Item getRelicByName(String name) {
        return switch (name.toLowerCase()) {
            case "void" -> Relics.VOID;
            case "shadow" -> Relics.SHADOW_NEW;
            default -> null;
        };
    }

    private static CompletableFuture<Suggestions> suggestPlayers(CommandContext<ServerCommandSource> ctx, SuggestionsBuilder builder) {
        ServerCommandSource source = ctx.getSource();
        for (ServerPlayerEntity player : source.getServer().getPlayerManager().getPlayerList()) {
            builder.suggest(player.getName().getString());
        }
        return builder.buildFuture();
    }

    private static CompletableFuture<Suggestions> suggestRelics(CommandContext<ServerCommandSource> ctx, SuggestionsBuilder builder) {
        for (String relic : AVAILABLE_RELICS) {
            builder.suggest(relic);
        }
        return builder.buildFuture();
    }
}
