package com.itemforge;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.MutableText;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

public class ForgeScreen extends Screen {
	/** Persists between openings so you never lose your work. */
	static ItemModel model = new ItemModel();
	private static Tab lastTab = Tab.GENERAL;

	private enum Tab {
		GENERAL("General"), NAME("Name"), LORE("Lore"), ENCHANTS("Enchants"),
		ATTRIBUTES("Attributes"), TOOLTIP("Tooltip"), ADVANCED("Advanced");
		final String label;
		Tab(String l) { label = l; }
	}

	private record Lbl(int x, int y, Text text) {}

	private static final String[] RARITIES = {"", "common", "uncommon", "rare", "epic"};
	private static final String[] WEAR_SLOTS = {"", "head", "chest", "legs", "feet", "body", "mainhand", "offhand"};
	private static final String[] OPS = {"add_value", "add_multiplied_base", "add_multiplied_total"};
	private static final String[] OP_LABELS = {"Add", "x Base", "x Total"};
	private static final String[] ATTR_SLOTS = {"any", "mainhand", "offhand", "hand", "head", "chest", "legs", "feet", "armor", "body"};
	private static final String[] ATTRS = {
			"minecraft:attack_damage", "minecraft:attack_speed", "minecraft:attack_knockback", "minecraft:max_health",
			"minecraft:movement_speed", "minecraft:armor", "minecraft:armor_toughness", "minecraft:knockback_resistance",
			"minecraft:luck", "minecraft:max_absorption", "minecraft:scale", "minecraft:step_height",
			"minecraft:jump_strength", "minecraft:gravity", "minecraft:safe_fall_distance", "minecraft:fall_damage_multiplier",
			"minecraft:block_interaction_range", "minecraft:entity_interaction_range", "minecraft:mining_efficiency",
			"minecraft:block_break_speed", "minecraft:submerged_mining_speed", "minecraft:sneaking_speed",
			"minecraft:oxygen_bonus", "minecraft:water_movement_efficiency", "minecraft:movement_efficiency",
			"minecraft:sweeping_damage_ratio", "minecraft:explosion_knockback_resistance", "minecraft:burning_time",
			"minecraft:flying_speed"
	};
	private static final String[] ENCHANTS = {
			"protection", "fire_protection", "feather_falling", "blast_protection", "projectile_protection",
			"respiration", "aqua_affinity", "thorns", "depth_strider", "frost_walker", "soul_speed", "swift_sneak",
			"sharpness", "smite", "bane_of_arthropods", "knockback", "fire_aspect", "looting", "sweeping_edge",
			"lunge", "efficiency", "silk_touch", "unbreaking", "fortune", "power", "punch", "flame", "infinity",
			"luck_of_the_sea", "lure", "loyalty", "impaling", "riptide", "channeling", "multishot", "quick_charge",
			"piercing", "density", "breach", "wind_burst", "mending", "binding_curse", "vanishing_curse"
	};
	private static final Set<String> CURSES = Set.of("binding_curse", "vanishing_curse");
	private static final int PER_PAGE = 11;

	private final List<Lbl> labels = new ArrayList<>();
	private Tab tab = lastTab;
	private int enchPage = 0;
	private String status = "";
	private int left, previewX;
	private int lorePage = 0;

	public ForgeScreen() {
		super(Text.literal("ItemForge"));
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	// ------------------------------------------------------------ helpers

	private void label(int x, int y, String s) {
		labels.add(new Lbl(x, y, Text.literal(s)));
	}

	private TextFieldWidget field(int x, int y, int w, String value, int max, Consumer<String> onChange) {
		TextFieldWidget f = new TextFieldWidget(this.textRenderer, x, y, w, 18, Text.empty());
		f.setMaxLength(max);
		f.setText(value);
		f.setChangedListener(onChange);
		addDrawableChild(f);
		return f;
	}

	private ButtonWidget btn(int x, int y, int w, String text, Runnable action) {
		ButtonWidget b = ButtonWidget.builder(Text.literal(text), bb -> action.run()).dimensions(x, y, w, 18).build();
		addDrawableChild(b);
		return b;
	}

	private void toggle(int x, int y, int w, String name, BooleanSupplier get, Consumer<Boolean> set) {
		addDrawableChild(ButtonWidget.builder(Text.literal(name + ": " + (get.getAsBoolean() ? "ON" : "OFF")), bb -> {
			set.accept(!get.getAsBoolean());
			bb.setMessage(Text.literal(name + ": " + (get.getAsBoolean() ? "ON" : "OFF")));
		}).dimensions(x, y, w, 18).build());
	}

	private void cycle(int x, int y, int w, Supplier<String> label, Runnable step) {
		addDrawableChild(ButtonWidget.builder(Text.literal(label.get()), bb -> {
			step.run();
			bb.setMessage(Text.literal(label.get()));
		}).dimensions(x, y, w, 18).build());
	}

	private TextFieldWidget hexField(int x, int y, int w, IntSupplier get, IntConsumer set) {
		return field(x, y, w, hex(get.getAsInt()), 7, s -> {
			Integer v = parseHex(s);
			if (v != null) set.accept(v);
		});
	}

	private void palette(int x, int y, IntConsumer pick) {
		for (int i = 0; i < 16; i++) {
			final int rgb = TextUtil.PALETTE[i];
			addDrawableChild(ButtonWidget.builder(Text.literal("\u2588").setStyle(Style.EMPTY.withColor(rgb)), bb -> pick.accept(rgb))
					.dimensions(x + i * 17, y, 16, 14).build());
		}
	}

	private static String hex(int rgb) { return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF); }

	private static Integer parseHex(String s) {
		String h = s.trim();
		if (h.startsWith("#")) h = h.substring(1);
		if (h.length() != 6) return null;
		try { return Integer.parseInt(h, 16); } catch (NumberFormatException e) { return null; }
	}

	private static int parseInt(String s, int def) {
		try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return def; }
	}

	private static double parseDouble(String s, double def) {
		try { return Double.parseDouble(s.trim()); } catch (NumberFormatException e) { return def; }
	}

	private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

	private static String nextStr(String[] arr, String cur) {
		int i = Arrays.asList(arr).indexOf(cur);
		return arr[(i + 1) % arr.length];
	}

	private static String prevStr(String[] arr, String cur) {
		int i = Arrays.asList(arr).indexOf(cur);
		return arr[(i - 1 + arr.length * 2) % arr.length];
	}

	private static String pretty(String id) {
		if (id.startsWith("minecraft:")) id = id.substring(10);
		StringBuilder sb = new StringBuilder();
		for (String part : id.split("_")) {
			if (part.isEmpty()) continue;
			if (sb.length() > 0) sb.append(' ');
			sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
		}
		return sb.toString();
	}

	private static MutableText toText(List<TextUtil.Seg> segs) {
		MutableText root = Text.empty();
		for (TextUtil.Seg s : segs) {
			root.append(Text.literal(s.text()).setStyle(Style.EMPTY
					.withColor(s.color()).withBold(s.bold()).withItalic(s.italic())
					.withUnderline(s.underline()).withStrikethrough(s.strike()).withObfuscated(s.obf())));
		}
		return root;
	}

	// ------------------------------------------------------------ layout

	@Override
	protected void init() {
		labels.clear();
		left = Math.max(6, this.width / 2 - 340);
		previewX = Math.min(left + 500, this.width - 186);

		int tx = left;
		for (Tab t : Tab.values()) {
			ButtonWidget b = ButtonWidget.builder(Text.literal(t.label), bb -> {
				tab = t;
				lastTab = t;
				clearAndInit();
			}).dimensions(tx, 6, 68, 18).build();
			b.active = t != tab;
			addDrawableChild(b);
			tx += 70;
		}

		switch (tab) {
			case GENERAL -> initGeneral();
			case NAME -> initName();
			case LORE -> initLore();
			case ENCHANTS -> initEnchants();
			case ATTRIBUTES -> initAttributes();
			case TOOLTIP -> initTooltip();
			case ADVANCED -> initAdvanced();
		}
		initBottom();
	}

	private void initBottom() {
		int y = this.height - 26;
		int x = left;
		btn(x, y, 100, "Give to me", () -> send(model.giveCommand()));
		x += 104;
		btn(x, y, 120, "Replace held item", () -> send(model.replaceCommand()));
		x += 124;
		btn(x, y, 100, "Copy /give", () -> {
			if (this.client != null) this.client.keyboard.setClipboard("/" + model.giveCommand());
			status = "Command copied to clipboard.";
		});
		x += 104;
		btn(x, y, 60, "Reset", () -> {
			model = new ItemModel();
			status = "Reset to defaults.";
			clearAndInit();
		});
		x += 64;
		btn(x, y, 60, "Close", this::close);
	}

	private void send(String cmd) {
		if (this.client == null || this.client.player == null) return;
		this.client.player.networkHandler.sendChatCommand(cmd);
		status = "Sent! Needs OP / cheats. Any error shows in chat.";
	}

	// ------------------------------------------------------------ tabs

	private void initGeneral() {
		int x = left + 110;
		label(left, 41, "Item ID");
		field(x, 36, 200, model.itemId, 100, s -> model.itemId = s.trim());
		btn(x + 204, 36, 80, "Held item", () -> {
			if (this.client != null && this.client.player != null) {
				ItemStack s = this.client.player.getMainHandStack();
				if (!s.isEmpty()) {
					model.itemId = Registries.ITEM.getId(s.getItem()).toString();
					clearAndInit();
				}
			}
		});

		label(left, 65, "Count");
		field(x, 60, 50, String.valueOf(model.count), 3, s -> model.count = clamp(parseInt(s, 1), 1, 99));

		label(left, 89, "Rarity (name color)");
		cycle(x + 20, 84, 120, () -> model.rarity.isEmpty() ? "Default" : pretty(model.rarity),
				() -> model.rarity = nextStr(RARITIES, model.rarity));

		label(left, 113, "Max stack (0=def)");
		field(x + 20, 108, 50, String.valueOf(model.maxStack), 2, s -> model.maxStack = clamp(parseInt(s, 0), 0, 99));

		label(left, 137, "Durability (0=def)");
		field(x + 20, 132, 70, String.valueOf(model.maxDamage), 7, s -> model.maxDamage = clamp(parseInt(s, 0), 0, 1_000_000));

		label(left, 161, "Enchant glint");
		cycle(x + 20, 156, 120, () -> new String[]{"Auto", "Always ON", "Always OFF"}[model.glint],
				() -> model.glint = (model.glint + 1) % 3);

		label(left, 185, "Wearable in slot");
		cycle(x + 20, 180, 120, () -> model.equippable.isEmpty() ? "None" : pretty(model.equippable),
				() -> model.equippable = nextStr(WEAR_SLOTS, model.equippable));

		int x2 = left + 330;
		toggle(x2, 60, 160, "Unbreakable", () -> model.unbreakable, v -> model.unbreakable = v);
		toggle(x2, 84, 160, "Fire proof item", () -> model.fireProof, v -> model.fireProof = v);
		toggle(x2, 108, 160, "Glider (elytra)", () -> model.glider, v -> model.glider = v);

		label(x2, 146, "Presets (replace everything):");
		btn(x2, 160, 160, "OP Sword", () -> { model = ItemModel.swordPreset(); clearAndInit(); });
		btn(x2, 182, 160, "OP Pickaxe", () -> { model = ItemModel.pickaxePreset(); clearAndInit(); });
		btn(x2, 204, 160, "God Chestplate", () -> { model = ItemModel.chestplatePreset(); clearAndInit(); });
	}

	/** Mode button + typed hex list + palette. Returns nothing; edits `stops` in place. */
	private void colorControls(int y, Supplier<ItemModel.ColorMode> getMode, Consumer<ItemModel.ColorMode> setMode,
							   List<Integer> stops) {
		cycle(left, y, 120, () -> "Mode: " + getMode.get().label, () -> setMode.accept(getMode.get().next()));
		label(left + 128, y + 5, "Hex colors:");
		final TextFieldWidget[] fr = new TextFieldWidget[1];
		StringBuilder sb = new StringBuilder();
		for (int c : stops) { if (sb.length() > 0) sb.append(", "); sb.append(hex(c)); }
		fr[0] = field(left + 200, y, 290, sb.toString(), Integer.MAX_VALUE, txt -> {
			List<Integer> parsed = new ArrayList<>();
			for (String part : txt.split("[,\\s]+")) {
				Integer v = parseHex(part);
				if (v != null) parsed.add(v);
			}
			if (!parsed.isEmpty()) { stops.clear(); stops.addAll(parsed); }
		});
		label(left, y + 24, "Palette (click to add; Solid mode replaces):");
		palette(left, y + 36, rgb -> {
			if (getMode.get() == ItemModel.ColorMode.SOLID) stops.clear();
			stops.add(rgb);
			StringBuilder t = new StringBuilder();
			for (int c : stops) { if (t.length() > 0) t.append(", "); t.append(hex(c)); }
			fr[0].setText(t.toString());
		});
		label(left, y + 56, "Solid = first color. Gradient = blends ALL colors in order. Rainbow ignores colors.");
		label(left, y + 68, "Example: #FF0000, #FFFF00, #00FF00, #00FFFF for a 4-color gradient.");
	}

	private void initName() {
		label(left, 36, "Name (any length)  codes: &c &l &o &n &m &k &r  and  &#RRGGBB");
		field(left, 47, 490, model.name, Integer.MAX_VALUE, s -> model.name = s);

		int y = 72, w = 96;
		toggle(left, y, w, "Bold", () -> model.bold, v -> model.bold = v);
		toggle(left + 98, y, w, "Italic", () -> model.italic, v -> model.italic = v);
		toggle(left + 196, y, w, "Underline", () -> model.underline, v -> model.underline = v);
		toggle(left + 294, y, w, "Strike", () -> model.strike, v -> model.strike = v);
		toggle(left + 392, y, w, "Magic", () -> model.obfuscated, v -> model.obfuscated = v);

		colorControls(100, () -> model.mode, v -> model.mode = v, model.nameStops);
	}

	private void initLore() {
		label(left, 36, "Lore lines (any length, & codes and &#RRGGBB work)");
		toggle(left + 392, 30, 98, "Italic", () -> model.loreItalic, v -> model.loreItalic = v);
		colorControls(50, () -> model.loreMode, v -> model.loreMode = v, model.loreStops);

		int per = 5;
		int pages = Math.max(1, (model.lore.size() + per - 1) / per);
		if (lorePage >= pages) lorePage = pages - 1;
		int y = 138;
		label(left, y, "Lines " + model.lore.size() + "   page " + (lorePage + 1) + "/" + pages);
		btn(left + 190, y - 5, 56, "< Prev", () -> { lorePage = (lorePage - 1 + pages) % pages; clearAndInit(); });
		btn(left + 248, y - 5, 56, "Next >", () -> { lorePage = (lorePage + 1) % pages; clearAndInit(); });
		btn(left + 310, y - 5, 90, "+ Add line", () -> {
			model.lore.add("");
			lorePage = (model.lore.size() - 1) / per;
			clearAndInit();
		});
		btn(left + 402, y - 5, 88, "- Remove", () -> {
			if (model.lore.size() > 1) model.lore.remove(model.lore.size() - 1); else model.lore.set(0, "");
			clearAndInit();
		});
		for (int i = 0; i < per; i++) {
			final int idx = lorePage * per + i;
			if (idx >= model.lore.size()) break;
			label(left, y + 21 + i * 22 + 5, String.valueOf(idx + 1));
			field(left + 16, y + 21 + i * 22, 474, model.lore.get(idx), Integer.MAX_VALUE, s -> model.lore.set(idx, s));
		}
	}

	private void setEnch(String key, int lvl) {
		lvl = clamp(lvl, 0, 255);
		if (lvl <= 0) model.enchants.remove(key); else model.enchants.put(key, lvl);
	}

	private void initEnchants() {
		int pages = (ENCHANTS.length + PER_PAGE - 1) / PER_PAGE;
		if (enchPage >= pages) enchPage = 0;
		for (int i = 0; i < PER_PAGE; i++) {
			int idx = enchPage * PER_PAGE + i;
			if (idx >= ENCHANTS.length) break;
			final String key = "minecraft:" + ENCHANTS[idx];
			int y = 36 + i * 22;
			label(left, y + 5, pretty(ENCHANTS[idx]));
			final TextFieldWidget[] fr = new TextFieldWidget[1];
			fr[0] = field(left + 152, y, 40, String.valueOf(model.enchants.getOrDefault(key, 0)), 3, s -> setEnch(key, parseInt(s, 0)));
			btn(left + 130, y, 20, "-", () -> {
				int v = Math.max(0, model.enchants.getOrDefault(key, 0) - 1);
				setEnch(key, v);
				fr[0].setText(String.valueOf(v));
			});
			btn(left + 194, y, 20, "+", () -> {
				int v = Math.min(255, model.enchants.getOrDefault(key, 0) + 1);
				setEnch(key, v);
				fr[0].setText(String.valueOf(v));
			});
		}

		int x = left + 250;
		label(x, 36, "Page " + (enchPage + 1) + " / " + pages);
		btn(x, 50, 70, "< Prev", () -> { enchPage = (enchPage - 1 + pages) % pages; clearAndInit(); });
		btn(x + 74, 50, 70, "Next >", () -> { enchPage = (enchPage + 1) % pages; clearAndInit(); });
		label(x, 80, "Bulk (skips curses):");
		btn(x, 94, 144, "All \u2192 level 5", () -> bulk(5));
		btn(x, 116, 144, "All \u2192 level 10", () -> bulk(10));
		btn(x, 138, 144, "All \u2192 level 255", () -> bulk(255));
		btn(x, 160, 144, "Clear all", () -> { model.enchants.clear(); clearAndInit(); });
		label(x, 190, "Levels go 0-255 (0 removes).");
		label(x, 202, "Conflicting enchants are allowed.");
	}

	private void bulk(int lvl) {
		for (String e : ENCHANTS) if (!CURSES.contains(e)) model.enchants.put("minecraft:" + e, lvl);
		clearAndInit();
	}

	private void quickAttr(String id, double amt, String op, String slot) {
		if (model.attrs.size() >= 8) { status = "Max 8 modifiers in this editor (use Advanced for more)."; return; }
		model.attrs.add(new ItemModel.Attr(id, amt, op, slot));
		clearAndInit();
	}

	private static String shortAttr(String a) { return pretty(a); }

	private void initAttributes() {
		label(left, 34, "Warning: ANY modifier replaces the item's default attributes.");
		label(left, 45, "Swords/armor lose base damage/armor, so add them back yourself.");

		btn(left, 60, 90, "+ Modifier", () -> quickAttr("minecraft:attack_damage", 10, "add_value", "mainhand"));
		btn(left + 94, 60, 64, "Damage", () -> quickAttr("minecraft:attack_damage", 50, "add_value", "mainhand"));
		btn(left + 160, 60, 64, "Health", () -> quickAttr("minecraft:max_health", 20, "add_value", "mainhand"));
		btn(left + 226, 60, 64, "Speed", () -> quickAttr("minecraft:movement_speed", 0.5, "add_multiplied_base", "mainhand"));
		btn(left + 292, 60, 64, "Armor", () -> quickAttr("minecraft:armor", 10, "add_value", "mainhand"));
		btn(left + 358, 60, 64, "Reach", () -> quickAttr("minecraft:block_interaction_range", 4, "add_value", "mainhand"));

		for (int i = 0; i < model.attrs.size(); i++) {
			final ItemModel.Attr a = model.attrs.get(i);
			final int idx = i;
			int y = 86 + i * 22;
			int cx = left;

			final ButtonWidget nameBtn = ButtonWidget.builder(Text.literal(shortAttr(a.attribute)), bb -> {
				a.attribute = nextStr(ATTRS, a.attribute);
				bb.setMessage(Text.literal(shortAttr(a.attribute)));
			}).dimensions(cx + 18, y, 130, 18).build();
			addDrawableChild(ButtonWidget.builder(Text.literal("<"), bb -> {
				a.attribute = prevStr(ATTRS, a.attribute);
				nameBtn.setMessage(Text.literal(shortAttr(a.attribute)));
			}).dimensions(cx, y, 16, 18).build());
			addDrawableChild(nameBtn);
			cx += 18 + 130 + 2;
			addDrawableChild(ButtonWidget.builder(Text.literal(">"), bb -> {
				a.attribute = nextStr(ATTRS, a.attribute);
				nameBtn.setMessage(Text.literal(shortAttr(a.attribute)));
			}).dimensions(cx, y, 16, 18).build());
			cx += 20;

			field(cx, y, 56, numStr(a.amount), 12, s -> a.amount = parseDouble(s, a.amount));
			cx += 60;

			cycle(cx, y, 62, () -> OP_LABELS[Arrays.asList(OPS).indexOf(a.operation)],
					() -> a.operation = nextStr(OPS, a.operation));
			cx += 64;
			cycle(cx, y, 66, () -> a.slot, () -> a.slot = nextStr(ATTR_SLOTS, a.slot));
			cx += 68;
			btn(cx, y, 18, "x", () -> { model.attrs.remove(idx); clearAndInit(); });
		}
		if (model.attrs.isEmpty()) label(left, 90, "No modifiers yet. Use the buttons above.");
	}

	private static String numStr(double d) {
		return java.math.BigDecimal.valueOf(d).stripTrailingZeros().toPlainString();
	}

	private void initTooltip() {
		label(left, 36, "Control what shows up when you hover the item:");
		toggle(left, 54, 220, "Hide ENTIRE tooltip", () -> model.hideAll, v -> model.hideAll = v);
		toggle(left, 80, 220, "Hide enchantment list", () -> model.hideEnchants, v -> model.hideEnchants = v);
		toggle(left, 106, 220, "Hide 'Unbreakable' line", () -> model.hideUnbreakable, v -> model.hideUnbreakable = v);
		toggle(left, 132, 220, "Hide attribute lines", () -> model.hideAttributes, v -> model.hideAttributes = v);
		label(left, 166, "The enchant glint is set on the General tab");
		label(left, 178, "(Auto / Always ON / Always OFF), so you can have");
		label(left, 190, "enchants with no glint, or glint with no enchants.");
	}

	private void initAdvanced() {
		label(left, 36, "Raw extra components (appended inside the [ ] of the command):");
		field(left, 48, 490, model.raw, Integer.MAX_VALUE, s -> model.raw = s);
		label(left, 72, "Example: custom_model_data={floats:[1.0]},repair_cost=0,food={nutrition:20,saturation:20}");
		label(left, 84, "Anything valid in /give works here, including datapack enchantments.");
		label(left, 104, "Resulting command (check it before sending):");
	}

	// ------------------------------------------------------------ rendering

	@Override
	public void render(DrawContext g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		for (Lbl l : labels) g.drawText(this.textRenderer, l.text(), l.x(), l.y(), 0xFFD0D0D0, true);

		if (tab == Tab.ADVANCED) {
			String cmd = "/" + model.giveCommand();
			List<OrderedText> lines = this.textRenderer.wrapLines(Text.literal(cmd), 490);
			int y = 118;
			for (int i = 0; i < lines.size() && i < 12; i++) {
				g.drawText(this.textRenderer, lines.get(i), left, y, 0xFF8FE08F, false);
				y += 10;
			}
			g.drawText(this.textRenderer, Text.literal("Length: " + cmd.length() + " chars"), left, y + 6, 0xFFAAAAAA, true);
		}

		if (!status.isEmpty()) {
			g.drawText(this.textRenderer, Text.literal(status), left, this.height - 40, 0xFFFFDD66, true);
		}
		drawPreview(g);
	}

	private void drawPreview(DrawContext g) {
		int x = previewX, y = 34;
		int w = Math.max(60, Math.min(180, this.width - x - 4));
		int h = Math.min(260, this.height - 80);
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF8030C0);
		g.fill(x, y, x + w, y + h, 0xF0100010);

		Identifier id = Identifier.tryParse(model.fullItemId());
		ItemStack stack = (id != null && Registries.ITEM.containsId(id)) ? new ItemStack(Registries.ITEM.get(id)) : new ItemStack(Items.BARRIER);
		if (model.glint == 1) stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
		if (model.glint == 2) stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, false);

		g.drawItem(stack, x + 6, y + 6);
		g.drawText(this.textRenderer, Text.literal("x" + model.count), x + 28, y + 11, 0xFFFFFFFF, true);

		g.enableScissor(x, y, x + w, y + h);
		int ty = y + 30;
		List<Text> lines = new ArrayList<>();
		if (model.hideAll) {
			lines.add(Text.literal("(tooltip hidden)").formatted(Formatting.DARK_GRAY));
		} else {
			List<TextUtil.Seg> nm = model.nameSegs();
			lines.add(nm.isEmpty() ? stack.getName() : toText(nm));
			if (!model.hideEnchants) {
				for (Map.Entry<String, Integer> e : model.enchants.entrySet())
					if (e.getValue() > 0) lines.add(Text.literal(pretty(e.getKey()) + " " + e.getValue()).formatted(Formatting.GRAY));
			}
			for (String l : model.lore) if (l != null && !l.isEmpty()) lines.add(toText(model.loreSegs(l)));
			if (model.unbreakable && !model.hideUnbreakable) lines.add(Text.literal("Unbreakable").formatted(Formatting.BLUE));
			if (!model.hideAttributes) {
				for (ItemModel.Attr a : model.attrs) {
					String amt;
					if (a.operation.equals("add_value")) amt = (a.amount >= 0 ? "+" : "") + numStr(a.amount);
					else amt = (a.amount >= 0 ? "+" : "") + numStr(a.amount * 100) + "%";
					lines.add(Text.literal("[" + a.slot + "] " + amt + " " + pretty(a.attribute)).formatted(Formatting.BLUE));
				}
			}
		}
		for (Text t : lines) {
			g.drawText(this.textRenderer, t, x + 6, ty, 0xFFFFFFFF, true);
			ty += 10;
		}
		g.disableScissor();
		g.drawText(this.textRenderer, Text.literal("Preview (approximate)"), x, y + h + 4, 0xFF888888, true);
	}
}
