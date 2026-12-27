package com.zacmods.echocoffer;

import java.util.Set;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemResource;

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
	 * Kinds of item data that can't hide anything: names, damage, enchantments, colors, trims, potions,
	 * books, maps and the like. An item whose data (beyond what every item of its kind has anyway) is all
	 * of these kinds is safe to copy, whichever mod it's from. Any other data, such as another mod's own,
	 * {@code minecraft:custom_data}, a mob in a bucket or a loot table, could be hiding contents, so the
	 * coffer won't copy it unless the item is in the {@code zacs_echo_coffer:can_duplicate} tag.
	 * Containers and bundles are listed because their contents are checked separately.
	 * Names, not code constants, so the list builds on every Minecraft version.
	 */
	private static final Set<String> HARMLESS_DATA = Set.of(
			"attribute_modifiers", "banner_patterns", "base_color", "block_state", "bundle_contents",
			"container", "custom_model_data", "custom_name", "damage", "damage_resistant", "debug_stick_state",
			"dyed_color",
			"enchantable", "enchantment_glint_override", "enchantments", "equippable", "firework_explosion",
			"fireworks", "glider", "instrument", "item_model", "item_name", "jukebox_playable",
			"lodestone_tracker", "lore", "map_color", "map_decorations", "map_id", "map_post_processing",
			"max_damage", "note_block_sound", "ominous_bottle_amplifier", "painting/variant", "pot_decorations",
			"potion_contents", "potion_duration_scale", "profile", "rarity", "recipes", "repair_cost",
			"repairable", "stored_enchantments", "suspicious_stew_effects", "tooltip_display",
			"tooltip_style", "trim", "unbreakable", "writable_book_content", "written_book_content");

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

	private static <T> boolean isDefault(net.minecraft.core.component.TypedDataComponent<T> component, ItemStack plain) {
		return java.util.Objects.equals(plain.get(component.type()), component.value());
	}

	/** True if the item carries any data, beyond its kind's defaults, that isn't on the harmless list. */
	public static boolean hasUnknownData(ItemStack stack) {
		ItemStack plain = new ItemStack(stack.getItem());

		for (net.minecraft.core.component.TypedDataComponent<?> component : stack.getComponents()) {
			if (isDefault(component, plain)) {
				continue; // every item of this kind has it
			}
			var name = net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(component.type());

			if (name == null || !name.getNamespace().equals("minecraft") || !HARMLESS_DATA.contains(name.getPath())) {
				return true;
			}
		}
		return false;
	}

	/** True if the item has other items inside it (shulker box, bundle, a chest picked up with its contents...). */
	public static boolean holdsItems(ItemStack stack) {
		ItemContainerContents contents = stack.get(DataComponents.CONTAINER);

		if (contents != null) {
			NonNullList<ItemStack> inside = NonNullList.withSize(256, ItemStack.EMPTY);
			contents.copyInto(inside);

			for (ItemStack item : inside) {
				if (!item.isEmpty()) {
					return true;
				}
			}
		}

		BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);

		if (bundle != null && !bundle.isEmpty()) {
			return true;
		}

		// Backpacks and the like from other mods that expose NeoForge's item handler.
		try {
			ResourceHandler<ItemResource> handler = stack.getCapability(Capabilities.Item.ITEM, ItemAccess.forStack(stack));

			if (handler != null) {
				for (int i = 0; i < handler.size(); i++) {
					if (!handler.getResource(i).isEmpty() && handler.getAmountAsLong(i) > 0) {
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
}
