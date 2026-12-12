package dev.mobmorph.ability;

import net.minecraft.world.entity.EntityTypes;
import dev.mobmorph.MorphData;
import dev.mobmorph.Morphs;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.CustomData;

/**
 * Every mob comes with its own gear: skeletons get their bow, pillagers their crossbow, vindicators their axe...
 * Kit items never break, bows/crossbows never need arrows, and the gear vanishes when you stop being that mob
 * (it can't be dropped, kept on death, or smuggled out in a chest).
 */
public final class Kits {
	private Kits() {}

	private static final String KEY = "mobmorph_kit";

	private static final Map<EntityType<?>, List<Item>> DEFAULTS = Map.ofEntries(
		Map.entry(EntityTypes.SKELETON, List.of(Items.BOW)),
		Map.entry(EntityTypes.STRAY, List.of(Items.BOW)),
		Map.entry(EntityTypes.BOGGED, List.of(Items.BOW)),
		Map.entry(EntityTypes.PARCHED, List.of(Items.BOW)),
		Map.entry(EntityTypes.ILLUSIONER, List.of(Items.BOW)),
		Map.entry(EntityTypes.WITHER_SKELETON, List.of(Items.STONE_SWORD)),
		Map.entry(EntityTypes.PILLAGER, List.of(Items.CROSSBOW)),
		Map.entry(EntityTypes.PIGLIN, List.of(Items.GOLDEN_SWORD, Items.CROSSBOW)),
		Map.entry(EntityTypes.PIGLIN_BRUTE, List.of(Items.GOLDEN_AXE)),
		Map.entry(EntityTypes.ZOMBIFIED_PIGLIN, List.of(Items.GOLDEN_SWORD)),
		Map.entry(EntityTypes.VINDICATOR, List.of(Items.IRON_AXE)),
		Map.entry(EntityTypes.VEX, List.of(Items.IRON_SWORD)),
		Map.entry(EntityTypes.DROWNED, List.of(Items.TRIDENT)),
		Map.entry(EntityTypes.SNOW_GOLEM, List.of(Items.SNOWBALL))
	);

	/** Items that get topped back up when used up or thrown away (snowballs, tridents). */
	private static final Map<Item, Integer> REFILL = Map.of(Items.SNOWBALL, 16, Items.TRIDENT, 1);

	public static boolean isKit(ItemStack stack) {
		return kitOwner(stack) != null;
	}

	/** The mob type a kit item belongs to, or null for normal items. */
	public static String kitOwner(ItemStack stack) {
		if (stack.isEmpty() || !stack.has(DataComponents.CUSTOM_DATA)) return null;
		CompoundTag tag = stack.get(DataComponents.CUSTOM_DATA).copyTag();
		return tag.getString(KEY).orElse(null);
	}

	/** Kit items held by anyone who isn't currently that mob crumble away. */
	public static boolean stillValid(ItemStack stack, Entity holder) {
		String owner = kitOwner(stack);
		if (owner == null) return true;
		if (!(holder instanceof Player p)) return false;
		MorphData data = Morphs.get(p);
		return data != null && BuiltInRegistries.ENTITY_TYPE.getKey(data.type()).toString().equals(owner);
	}

	private static ItemStack mark(ItemStack stack, EntityType<?> type) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putString(KEY, BuiltInRegistries.ENTITY_TYPE.getKey(type).toString()));
		return stack;
	}

	/** What this mob carries: whatever it was actually holding, plus its usual weapon. */
	public static List<ItemStack> kitFor(LivingEntity shadow) {
		List<ItemStack> out = new ArrayList<>();
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
			ItemStack held = shadow.getItemBySlot(slot);
			if (!held.isEmpty()) out.add(held.copy());
		}
		for (Item item : DEFAULTS.getOrDefault(shadow.getType(), List.of())) {
			if (out.stream().noneMatch(s -> s.is(item))) out.add(new ItemStack(item, REFILL.getOrDefault(item, 1)));
		}
		out.forEach(s -> mark(s, shadow.getType()));
		return out;
	}

	public static void give(ServerPlayer p, LivingEntity shadow) {
		for (ItemStack stack : kitFor(shadow)) p.getInventory().add(stack);
	}

	/** Puts back kit items that were thrown or used up (a thrown trident, the last snowball). */
	public static void refill(ServerPlayer p, LivingEntity shadow) {
		Inventory inv = p.getInventory();
		for (ItemStack want : kitFor(shadow)) {
			int have = 0;
			for (int i = 0; i < inv.getContainerSize(); i++) {
				ItemStack s = inv.getItem(i);
				if (s.is(want.getItem()) && isKit(s)) have += s.getCount();
			}
			if (have == 0 || REFILL.containsKey(want.getItem()) && have < want.getCount() && want.getItem() == Items.SNOWBALL) {
				if (have > 0) want.setCount(want.getCount() - have);
				inv.add(want);
			}
		}
	}

	public static void strip(Player p) {
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (isKit(inv.getItem(i))) inv.setItem(i, ItemStack.EMPTY);
		}
		if (isKit(p.containerMenu.getCarried())) p.containerMenu.setCarried(ItemStack.EMPTY);
	}

	/** Endless ammo for a kit bow/crossbow, with the right tips (stray slowness, bogged poison, parched weakness). */
	public static ItemStack ammoFor(Player p) {
		MorphData data = Morphs.get(p);
		EntityType<?> type = data == null ? null : data.type();
		MobEffectInstance effect = type == EntityTypes.STRAY ? new MobEffectInstance(MobEffects.SLOWNESS, 600)
			: type == EntityTypes.BOGGED ? new MobEffectInstance(MobEffects.POISON, 100)
			: type == EntityTypes.PARCHED ? new MobEffectInstance(MobEffects.WEAKNESS, 600)
			: null;
		if (effect == null) return new ItemStack(Items.ARROW);
		ItemStack tipped = new ItemStack(Items.TIPPED_ARROW);
		tipped.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.empty(), List.of(effect), Optional.empty()));
		return tipped;
	}
}
