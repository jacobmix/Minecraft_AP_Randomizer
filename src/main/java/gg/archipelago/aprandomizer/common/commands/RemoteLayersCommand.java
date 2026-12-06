package gg.archipelago.aprandomizer.common.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import gg.archipelago.aprandomizer.APRandomizer;
import gg.archipelago.aprandomizer.common.Utils.Utils;
import gg.archipelago.aprandomizer.managers.advancementmanager.LayerManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber
public class RemoteLayersCommand {

    public static void Register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("remotelayers")
                .executes(RemoteLayersCommand::status)
                .then(Commands.literal("on")
                    .requires(source -> source.hasPermission(2))
                    .executes(context -> set(context, true)))
                .then(Commands.literal("off")
                    .requires(source -> source.hasPermission(2))
                    .executes(context -> set(context, false)))
                .then(Commands.literal("default")
                    .requires(source -> source.hasPermission(2))
                    .executes(context -> set(context, null)))
        );
    }

    private static int status(CommandContext<CommandSourceStack> context) {
        boolean overridden = APRandomizer.worldData != null
            && APRandomizer.worldData.getClearRemoteLayersOverride() != null;
        String state = LayerManager.isRemoteClearEnabled() ? "§aon" : "§coff";
        String source = overridden ? "set in game" : "from the seed options";
        Utils.SendMessage(context.getSource(),
            "§eClearing remotely checked layers: " + state + " §7(" + source + ")");
        return 1;
    }

    private static int set(CommandContext<CommandSourceStack> context, Boolean value) {
        if (APRandomizer.worldData == null) return 0;
        APRandomizer.worldData.setClearRemoteLayersOverride(value);
        boolean enabled = LayerManager.isRemoteClearEnabled();
        Utils.sendMessageToAll("§eClearing remotely checked layers is now "
            + (enabled ? "§aon" : "§coff") + "§e.");

        // Catch up on layers checked while the behaviour was off.
        if (enabled && APRandomizer.isConnected()) {
            APRandomizer.getLayerManager()
                .clearLayersFromServer(APRandomizer.getAP().getLocationManager().getCheckedLocations());
        }
        return 1;
    }

    @SubscribeEvent
    static void onRegisterCommandsEvent(RegisterCommandsEvent event) {
        RemoteLayersCommand.Register(event.getDispatcher());
    }
}
