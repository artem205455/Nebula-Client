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

        fun health() = PlayerStat("health", "Health", "Current and maximum health, including absorption.", "HP", 120) {
            val current = Math.ceil(it.health.toDouble()).toInt()
            val max = Math.ceil(it.maxHealth.toDouble()).toInt()
            val absorption = Math.ceil(it.absorptionAmount.toDouble()).toInt()
            "$current / $max" + if (absorption > 0) " +$absorption" else ""
        }

        fun hunger() = PlayerStat("hunger", "Hunger", "Food level and current saturation.", "Food", 146) {
            val food = it.foodStats
            val saturation = Math.round(food.saturationLevel * 10F) / 10F
            "${food.foodLevel} / 20  ·  $saturation sat"
        }

        fun experience() = PlayerStat("experience", "Experience", "Level and progress to the next level.", "XP", 172) {
            "Level ${it.experienceLevel}  ·  ${(it.experience * 100).toInt().coerceIn(0, 100)}%"
        }

        fun effects() = PlayerStat("effects", "Active effects", "Number of active effects and the shortest remaining duration.", "Effects", 198) {
            val active = it.activePotionEffects
            val shortest = active.minOfOrNull { effect -> effect.duration }
            if (shortest == null) "None" else {
                val seconds = maxOf(0, shortest / 20 + if (shortest % 20 > 0) 1 else 0)
                "${active.size} active  ·  ${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
            }
        }

        fun biome() = PlayerStat("biome", "Biome", "The biome at your position.", "Biome", 225) {
            it.worldObj.getBiomeGenForCoords(net.minecraft.util.BlockPos(it.posX, it.posY, it.posZ)).biomeName
        }

        fun worldClock() = PlayerStat("worldclock", "World clock", "Current in-game time on the world clock.", "World", 251) {
            val ticks = Math.floorMod(it.worldObj.worldTime, 24000L)
            val minutes = (ticks * 60 / 1000 + 360).toInt() % 1440
            val hour = (minutes / 60).toString().padStart(2, '0')
            val minute = (minutes % 60).toString().padStart(2, '0')
            "$hour:$minute"
        }

        fun chunk() = PlayerStat("chunk", "Chunk position", "Coordinates from 0 to 15 inside the current chunk.", "Chunk", 277) {
            "X ${Math.floorMod(kotlin.math.floor(it.posX).toInt(), 16)}   Z ${Math.floorMod(kotlin.math.floor(it.posZ).toInt(), 16)}"
        }

        fun count() = PlayerStat("itemcount", "Item counter", "Matching held items in your inventory.", "Items", 94) {
            val item = it.heldItem
            if (item == null) "0" else it.inventory.mainInventory.sumOf { stack ->
                if (stack != null && stack.isItemEqual(item)) stack.stackSize else 0
            }.toString()
        }
    }
}
