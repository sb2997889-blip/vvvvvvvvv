package pulse.mixin;

import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pulse.BadgeClient;

@Mixin(PlayerListHud.class)
public class PlayerListHudMixin {
    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
    private void healvisuals$badge(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
        if (BadgeClient.has(entry.getProfile().id()))
            cir.setReturnValue(cir.getReturnValue().copy().append(Text.literal(" \uE000").formatted(Formatting.WHITE)));
    }
}
