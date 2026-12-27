package com.zacmods.echocoffer.test;

import java.util.List;

import com.zacmods.echocoffer.Duplication;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;

/** What the coffer will and won't copy. */
public class EchoCofferGameTests {
	private static final String ARENA = "zacs_echo_coffer_test:arena";

	private static void copies(GameTestHelper helper, ItemStack stack, String what) {
		helper.assertTrue(Duplication.canDuplicate(stack),
				Component.literal(what + " should copy, but got " + Duplication.refusal(stack)));
	}

	private static void refuses(GameTestHelper helper, ItemStack stack, String expected, String what) {
		helper.assertTrue(expected.equals(Duplication.refusal(stack)),
				Component.literal(what + " should be refused with " + expected + ", got " + Duplication.refusal(stack)));
	}

	@GameTest(structure = ARENA)
	public void plainAndEverydayItemsCopy(GameTestHelper helper) {
		copies(helper, new ItemStack(Items.DIAMOND, 64), "a stack of diamonds");

		ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
		sword.setDamageValue(100);
		sword.set(DataComponents.CUSTOM_NAME, Component.literal("Biter"));
		sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
				.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 5);
		copies(helper, sword, "a named, worn, enchanted sword");

		ItemStack box = new ItemStack(Items.SHULKER_BOX);
		box.set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
		copies(helper, box, "an empty shulker box");
		helper.succeed();
	}

	@GameTest(structure = ARENA)
	public void itemsWithThingsInsideAreRefused(GameTestHelper helper) {
		ItemStack box = new ItemStack(Items.SHULKER_BOX);
		box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND))));
		refuses(helper, box, "message.zacs_echo_coffer.refused_contents", "a shulker box with a diamond in it");

		// Stands in for another mod's own data: a backpack's contents, a mob in a jar...
		CompoundTag tag = new CompoundTag();
		tag.putString("backpack_id", "1234");
		ItemStack modded = new ItemStack(Items.LEATHER);
		modded.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		refuses(helper, modded, "message.zacs_echo_coffer.refused_data", "an item with custom data");

		refuses(helper, new ItemStack(Items.ECHO_SHARD), "message.zacs_echo_coffer.refused", "an echo shard");
		helper.succeed();
	}
}
