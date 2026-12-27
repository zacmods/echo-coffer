package com.zacmods.echocoffer;

import java.util.Set;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import net.neoforged.neoforge.common.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * What the duplicator will and won't copy.
 *
 * <p>Anything goes (enchanted gear, whole stacks, the dragon egg) except:
 * <ul>
 *   <li>echo shards, which are its fuel (copying them would mean endless fuel),</li>
 *   <li>the duplicator itself (endless duplicators),</li>
 *   <li>anything that holds other items: filled shulker boxes, bundles and other containers,
 *       so shards or duplicators can't be smuggled in,</li>
 *   <li>anything carrying data that isn't on the {@link #HARMLESS_DATA} list (another mod's own
 *       data could be anything: a backpack's contents, a mob in a jar, armor in a bracket), unless
 *       it's in the {@code zacs_echo_coffer:can_duplicate} item tag, and</li>
 *   <li>anything in the {@code zacs_echo_coffer:cannot_duplicate} item tag (server owners can add
 *       to both tags with a data pack).</li>
 * </ul>
 * Empty shulker boxes and bundles are fine.
 */
public final class Duplication {
	/**
	 * Item data that can't hide anything: names, damage, enchantments, colors, trims, potions, books,
	 * maps and the like. An item whose data is all of these is safe to copy, whichever mod it's from.
	 * Any other data, such as another mod's own, a mob in a bucket or a loot table, could be hiding
	 * contents, so the coffer won't copy it unless the item is in the {@code zacs_echo_coffer:can_duplicate}
	 * tag. Items lists are checked separately, so an empty one doesn't count.
	 */
	private static final Set<String> HARMLESS_DATA = Set.of(
			"AttributeModifiers", "BlockStateTag", "CustomModelData", "CustomPotionColor", "Items",
			"CustomPotionEffects", "Damage", "DebugProperty", "Decorations", "Effects", "Enchantments",
			"Explosion", "Fireworks", "HideFlags", "LodestoneDimension", "LodestonePos", "LodestoneTracked",
			"Potion", "Recipes", "RepairCost", "SkullOwner", "StoredEnchantments", "Trim", "Unbreakable",
			"author", "display", "effects", "filtered_pages", "filtered_title", "generation", "instrument", "map",
			"map_scale_direction", "map_to_lock", "pages", "resolved", "title");
	/** What a shield's or banner's block data may hold: its pattern (and an empty item list). */
	private static final Set<String> HARMLESS_BLOCK_DATA = Set.of("Base", "Items", "Patterns", "id");

	public static final TagKey<Item> CANNOT_DUPLICATE = TagKey.create(Registries.ITEM, EchoCofferMod.id("cannot_duplicate"));
	/** Items a data pack vouches for: their extra data is never a reason to refuse them (items inside still are). */
	public static final TagKey<Item> CAN_DUPLICATE = TagKey.create(Registries.ITEM, EchoCofferMod.id("can_duplicate"));

	private Duplication() {
	}

	public static boolean isFuel(ItemStack stack) {
		return stack.is(Items.ECHO_SHARD);
	}

	public static boolean canDuplicate(ItemStack stack) {
		return refusal(stack) == null;
	}

	/** Why the coffer won't copy this, as a message key, or null if it will. */
	public static String refusal(ItemStack stack) {
		if (stack.isEmpty() || isFuel(stack) || stack.is(EchoCofferMod.ITEM.get()) || stack.is(CANNOT_DUPLICATE)) {
			return "message.zacs_echo_coffer.refused";
		}
		if (holdsItems(stack)) {
			return "message.zacs_echo_coffer.refused_contents";
		}
		if (!stack.is(CAN_DUPLICATE) && hasUnknownData(stack)) {
			return "message.zacs_echo_coffer.refused_data";
		}
		return null;
	}

	/** True if the item carries any data that isn't on the harmless list. */
	public static boolean hasUnknownData(ItemStack stack) {
		CompoundTag tag = stack.getTag();
		if (tag == null) {
			return false;
		}
		for (String key : tag.getAllKeys()) {
			if (key.equals("BlockEntityTag")) {
				if (!HARMLESS_BLOCK_DATA.containsAll(tag.getCompound(key).getAllKeys())) {
					return true;
				}
			} else if (!HARMLESS_DATA.contains(key)) {
				return true;
			}
		}
		return false;
	}

	/** True if the item has other items inside it (shulker box, bundle, a chest picked up with its contents...). */
	public static boolean holdsItems(ItemStack stack) {
		// Shulker boxes, and chests or barrels picked up with their contents, keep them in BlockEntityTag.
		if (hasItemList(BlockItem.getBlockEntityData(stack))) {
			return true;
		}

		// Bundles keep theirs directly in the item's own tag, and so do many backpacks from other mods.
		if (hasItemList(stack.getTag())) {
			return true;
		}

		// Backpacks and the like from other mods that expose NeoForge's item handler.
		try {
			IItemHandler handler = stack.getCapability(Capabilities.ITEM_HANDLER).resolve().orElse(null);

			if (handler != null) {
				for (int slot = 0; slot < handler.getSlots(); slot++) {
					if (!handler.getStackInSlot(slot).isEmpty()) {
						return true;
					}
				}
			}
		} catch (RuntimeException e) {
			// If another mod's item handler misbehaves, be safe and refuse it.
			return true;
		}

		return false;
	}

	private static boolean hasItemList(CompoundTag tag) {
		return tag != null && tag.contains("Items", Tag.TAG_LIST) && !tag.getList("Items", Tag.TAG_COMPOUND).isEmpty();
	}
}
