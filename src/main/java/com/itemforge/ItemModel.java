package com.itemforge;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Everything the editor can set, plus the logic that turns it into a /give command. */
public class ItemModel {
	public enum ColorMode {
		SOLID("Solid"), GRADIENT("Gradient"), RAINBOW("Rainbow");
		public final String label;
		ColorMode(String l) { label = l; }
		public ColorMode next() { return values()[(ordinal() + 1) % values().length]; }
	}

	public static class Attr {
		public String attribute = "minecraft:attack_damage";
		public double amount = 10;
		public String operation = "add_value";
		public String slot = "mainhand";

		public Attr() {}
		public Attr(String attribute, double amount, String operation, String slot) {
			this.attribute = attribute; this.amount = amount; this.operation = operation; this.slot = slot;
		}
	}

	// General
	public String itemId = "minecraft:diamond_sword";
	public int count = 1;
	public String rarity = "";
	public int maxStack = 0;      // 0 = default
	public int maxDamage = 0;     // 0 = default
	public int glint = 0;         // 0 auto, 1 force on, 2 force off
	public boolean unbreakable, fireProof, glider;
	public String equippable = "";

	// Name & lore
	public String name = "My Item";
	public ColorMode mode = ColorMode.SOLID;
	public final List<Integer> nameStops = new ArrayList<>(List.of(0xFFAA00, 0xFF55FF));
	public boolean bold, italic, underline, strike, obfuscated;
	public final List<String> lore = new ArrayList<>(List.of(""));
	public ColorMode loreMode = ColorMode.SOLID;
	public final List<Integer> loreStops = new ArrayList<>(List.of(0xAAAAAA));
	public boolean loreItalic;

	// Enchants / attributes
	public final Map<String, Integer> enchants = new LinkedHashMap<>();
	public final List<Attr> attrs = new ArrayList<>();

	// Tooltip
	public boolean hideAll, hideEnchants, hideUnbreakable, hideAttributes;

	// Advanced
	public String raw = "";

	public String fullItemId() {
		String s = itemId == null ? "" : itemId.trim().toLowerCase(Locale.ROOT);
		if (s.isEmpty()) s = "stone";
		return s.contains(":") ? s : "minecraft:" + s;
	}

	public List<TextUtil.Seg> nameSegs() {
		if (name == null || name.isEmpty()) return List.of();
		return TextUtil.build(name, bold, italic, underline, strike, obfuscated, mode, nameStops);
	}

	public List<TextUtil.Seg> loreSegs(String line) {
		return TextUtil.build(line, false, loreItalic, false, false, false, loreMode, loreStops);
	}

	private static String num(double d) {
		return BigDecimal.valueOf(d).stripTrailingZeros().toPlainString();
	}

	/** The component list between [ ] in the command. */
	public String components() {
		List<String> c = new ArrayList<>();

		List<TextUtil.Seg> nm = nameSegs();
		if (!nm.isEmpty()) c.add("custom_name=" + TextUtil.toSnbt(nm));

		List<String> lr = new ArrayList<>();
		for (String l : lore) if (l != null && !l.isEmpty()) lr.add(TextUtil.toSnbt(loreSegs(l)));
		if (!lr.isEmpty()) c.add("lore=[" + String.join(",", lr) + "]");

		List<String> en = new ArrayList<>();
		for (Map.Entry<String, Integer> e : enchants.entrySet())
			if (e.getValue() > 0) en.add("\"" + e.getKey() + "\":" + e.getValue());
		if (!en.isEmpty()) c.add("enchantments={" + String.join(",", en) + "}");

		if (glint == 1) c.add("enchantment_glint_override=true");
		if (glint == 2) c.add("enchantment_glint_override=false");
		if (unbreakable) c.add("unbreakable={}");

		int stack = maxDamage > 0 ? 1 : maxStack;
		if (stack > 0) c.add("max_stack_size=" + stack);
		if (maxDamage > 0) c.add("max_damage=" + maxDamage);
		if (!rarity.isEmpty()) c.add("rarity=\"" + rarity + "\"");
		if (fireProof) c.add("damage_resistant={types:\"#minecraft:is_fire\"}");
		String slot = equippable;
		if (glider && slot.isEmpty()) slot = "chest";
		if (!slot.isEmpty()) c.add("equippable={slot:\"" + slot + "\"}");
		if (glider) c.add("glider={}");

		if (!attrs.isEmpty()) {
			List<String> a = new ArrayList<>();
			for (int i = 0; i < attrs.size(); i++) {
				Attr m = attrs.get(i);
				a.add("{type:\"" + m.attribute + "\",id:\"itemforge:mod" + i + "\",amount:" + num(m.amount)
						+ "d,operation:\"" + m.operation + "\",slot:\"" + m.slot + "\"}");
			}
			c.add("attribute_modifiers=[" + String.join(",", a) + "]");
		}

		List<String> hidden = new ArrayList<>();
		if (hideEnchants) hidden.add("\"minecraft:enchantments\"");
		if (hideUnbreakable) hidden.add("\"minecraft:unbreakable\"");
		if (hideAttributes) hidden.add("\"minecraft:attribute_modifiers\"");
		if (hideAll || !hidden.isEmpty()) {
			List<String> t = new ArrayList<>();
			if (hideAll) t.add("hide_tooltip:true");
			if (!hidden.isEmpty()) t.add("hidden_components:[" + String.join(",", hidden) + "]");
			c.add("tooltip_display={" + String.join(",", t) + "}");
		}

		String r = raw == null ? "" : raw.trim();
		while (r.startsWith(",")) r = r.substring(1).trim();
		while (r.endsWith(",")) r = r.substring(0, r.length() - 1).trim();
		if (!r.isEmpty()) c.add(r);

		return String.join(",", c);
	}

	private String stackString() {
		String comps = components();
		return fullItemId() + (comps.isEmpty() ? "" : "[" + comps + "]") + " " + count;
	}

	public String giveCommand() { return "give @s " + stackString(); }

	public String replaceCommand() { return "item replace entity @s weapon.mainhand with " + stackString(); }

	// ---------- presets

	public void ench(String id, int lvl) { enchants.put("minecraft:" + id, lvl); }

	private void nameColors(ColorMode md, int... cols) {
		mode = md;
		nameStops.clear();
		for (int c : cols) nameStops.add(c);
	}

	private void setLore(String... lines) {
		lore.clear();
		lore.addAll(List.of(lines));
	}

	public static ItemModel swordPreset() {
		ItemModel m = new ItemModel();
		m.itemId = "minecraft:netherite_sword";
		m.name = "Doom Blade";
		m.nameColors(ColorMode.GRADIENT, 0xFF0000, 0xFFAA00); m.bold = true;
		m.setLore("&7Forged in the heart of a dying star", "&c+100 Damage");
		for (String e : new String[]{"sharpness", "looting", "sweeping_edge", "unbreaking"}) m.ench(e, 10);
		m.ench("fire_aspect", 5); m.ench("knockback", 5); m.ench("mending", 1);
		m.unbreakable = true; m.hideUnbreakable = true;
		m.attrs.add(new Attr("minecraft:attack_damage", 100, "add_value", "mainhand"));
		m.attrs.add(new Attr("minecraft:attack_speed", 2, "add_value", "mainhand"));
		m.hideAttributes = true;
		return m;
	}

	public static ItemModel pickaxePreset() {
		ItemModel m = new ItemModel();
		m.itemId = "minecraft:netherite_pickaxe";
		m.name = "Rainbow Digger";
		m.nameColors(ColorMode.RAINBOW, 0xFFFFFF); m.bold = true;
		m.setLore("&7Mines everything. Instantly.");
		m.ench("efficiency", 10); m.ench("fortune", 10); m.ench("unbreaking", 10); m.ench("mending", 1);
		m.unbreakable = true; m.hideUnbreakable = true;
		m.attrs.add(new Attr("minecraft:block_interaction_range", 6, "add_value", "mainhand"));
		m.attrs.add(new Attr("minecraft:mining_efficiency", 100, "add_value", "mainhand"));
		m.attrs.add(new Attr("minecraft:attack_damage", 7, "add_value", "mainhand"));
		m.attrs.add(new Attr("minecraft:attack_speed", -2.8, "add_value", "mainhand"));
		return m;
	}

	public static ItemModel chestplatePreset() {
		ItemModel m = new ItemModel();
		m.itemId = "minecraft:netherite_chestplate";
		m.name = "Aegis of the Gods";
		m.nameColors(ColorMode.GRADIENT, 0x55FFFF, 0x5555FF, 0xFF55FF); m.bold = true;
		m.setLore("&7Wear it and become unstoppable");
		m.ench("protection", 10); m.ench("thorns", 5); m.ench("unbreaking", 10); m.ench("mending", 1);
		m.unbreakable = true; m.fireProof = true; m.hideUnbreakable = true;
		m.attrs.add(new Attr("minecraft:armor", 20, "add_value", "chest"));
		m.attrs.add(new Attr("minecraft:armor_toughness", 12, "add_value", "chest"));
		m.attrs.add(new Attr("minecraft:max_health", 40, "add_value", "chest"));
		m.attrs.add(new Attr("minecraft:knockback_resistance", 1, "add_value", "chest"));
		m.attrs.add(new Attr("minecraft:movement_speed", 0.2, "add_multiplied_base", "chest"));
		return m;
	}
}
