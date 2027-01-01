package com.nebula.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.xavier.stein.loader.api.Render;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.util.IChatComponent;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GuiNewChat.class)
abstract class ChatFontMixin {
    @WrapMethod(method = "drawChat(I)V")
    private void nebula$drawChat(int tick, Operation<Void> original) {
        Render.gameFont(() -> original.call(tick));
    }

    @WrapMethod(method = "setChatLine(Lnet/minecraft/util/IChatComponent;IIZ)V")
    private void nebula$wrapChat(IChatComponent text, int id, int tick, boolean displayOnly, Operation<Void> original) {
        Render.gameFont(() -> original.call(text, id, tick, displayOnly));
    }

    @WrapMethod(method = "getChatComponent(II)Lnet/minecraft/util/IChatComponent;")
    private IChatComponent nebula$chatHitTest(int mouseX, int mouseY, Operation<IChatComponent> original) {
        IChatComponent[] result = new IChatComponent[1];
        Render.gameFont(() -> result[0] = original.call(mouseX, mouseY));
        return result[0];
    }
}
