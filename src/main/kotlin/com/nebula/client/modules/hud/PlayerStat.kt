package com.nebula.client.modules.hud

import com.nebula.client.modules.HudModule
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityPlayerSP
import java.util.Locale

class PlayerStat(
    id: String, name: String, description: String, private val caption: String,
    y: Int, private val sample: (EntityPlayerSP) -> String,
) : HudModule(id, name, description, 180, y) {
    private var value = "—"

    override fun onTick() {
        value = Minecraft.getMinecraft().thePlayer?.let(sample) ?: "—"
    }

    override fun getWidth() = HudText.width(caption, value)
    override fun getHeight() = 18
    override fun renderHud(x: Int, y: Int) = HudText.draw(caption, value, x, y, shadow())

    companion object {
        fun speed() = PlayerStat("speedometer", "Speedometer", "Horizontal speed at 20 ticks/s.", "Speed", 16) {
            val distance = Math.hypot(it.posX - it.prevPosX, it.posZ - it.prevPosZ)
            String.format(Locale.ROOT, "%.1f b/s", distance * 20)
        }

        fun armor() = PlayerStat("armor", "Armor status", "Durability from helmet to boots.", "Armor", 42) {
            it.inventory.armorInventory.reversed().joinToString("  ") { item ->
                if (item == null || !item.isItemStackDamageable) "–"
                else (item.maxDamage - item.itemDamage).toString()
            }
        }

        fun tool() = PlayerStat("durability", "Durability", "Remaining uses of your held item.", "Tool", 68) {
            val item = it.heldItem
            if (item == null || !item.isItemStackDamageable) "—"
            else (item.maxDamage - item.itemDamage).toString() + " / " + item.maxDamage
        }

        fun count() = PlayerStat("itemcount", "Item counter", "Matching held items in your inventory.", "Items", 94) {
            val item = it.heldItem
            if (item == null) "0" else it.inventory.mainInventory.sumOf { stack ->
                if (stack != null && stack.isItemEqual(item)) stack.stackSize else 0
            }.toString()
        }
    }
}
