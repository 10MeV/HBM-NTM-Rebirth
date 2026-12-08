"""Materialize the reviewed 1.20.1 material tag catalogue and its shipped tag entries.

Recipe rewriting is deliberately a separate pass. This tool never reads x5896;
its eight explicitly requested new nuggets are the only scoped additions from it.
"""
from __future__ import annotations
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "src/main/resources/data"
MODELS = ROOT / "src/main/resources/assets/hbm_ntm_rebirth/models/item"
CATALOGUE = ROOT / "scripts/data/common_recipe_material_tags.json"
# Exact material identities, from the original OreDictManager registrations and
# modern HbmItemTagsProvider. None of these aliases changes material form.
MATERIALS = """iron gold copper titanium tungsten aluminium aluminum steel tcalloy cdalloy bismuth_bronze arsenic_bronze bscco lead bismuth arsenic calcium cadmium tantalium tantalum niobium beryllium cobalt boron silicon graphite carbon dura_steel polymer bakelite biorubber rubber pc pvc magnetized_tungsten combine_steel desh workers_alloy starmetal gunmetal weaponsteel saturnite meteorite dineutronium electronium euphemium osmiridium mercury neodymium borax sodium strontium slag cft zirconium lanthanium lanthanum asbestos fiberglass redstone red_copper uranium plutonium thorium th232 u233 u235 u238 pu238 pu239 pu240 pu241 pu_mix am241 am242 am_mix neptunium polonium technetium sr90 ra226 actinium co60 au198 pb209 gh336 schrabidium solinium schrabidate schraranium phosphorus white_phosphorus red_phosphorus coal lignite lapis diamond emerald quartz sulfur fluorite niter limestone cerium astatine at209 caesium cs137 bromine tennessine iodine i131 xe135 flux sawdust wood firebrick kevlar dalekanium paleogenite tektite volcanic sodalite alexandrite molysite chlorocalcite chlorophyte coltan wood ivory lithium tungsten_carbide mingrade australium chainsteel ferrouranium cement thermite fertilizer ice""".split()
ALIASES = {
 "aluminium": ["aluminum", "aluminium"], "aluminum": ["aluminum", "aluminium"],
 "tantalium": ["tantalum", "tantalium"], "tantalum": ["tantalum", "tantalium"],
 "lanthanium": ["lanthanum", "lanthanium"], "lanthanum": ["lanthanum", "lanthanium"],
 "desh": ["workers_alloy", "desh"], "red_copper": ["mingrade"],
 "tcalloy": ["tc_alloy"], "cdalloy": ["cd_alloy"],
 "th232": ["thorium232", "th232", "thorium"], "thorium": ["thorium232", "th232", "thorium"], "u233": ["uranium233", "u233"],
 "u235": ["uranium235", "u235"], "u238": ["uranium238", "u238"],
 "pu238": ["plutonium238", "pu238"], "pu239": ["plutonium239", "pu239"],
 "pu240": ["plutonium240", "pu240"], "pu241": ["plutonium241", "pu241"],
 "pu_mix": ["plutonium_rg"], "am241": ["americium241", "am241"],
 "am242": ["americium242", "am242"], "am_mix": ["americium_rg"],
 "neptunium": ["neptunium237", "np237"], "polonium": ["polonium210", "po210"],
 "technetium": ["technetium99", "tc99"], "sr90": ["strontium90", "sr90"],
 "ra226": ["radium226", "ra226"], "actinium": ["actinium227", "ac227"],
 "co60": ["cobalt60", "co60"], "au198": ["gold198", "au198"],
 "pb209": ["lead209", "pb209"], "gh336": ["ghiorsium336", "gh336"],
 "cs137": ["caesium137", "cs137"], "i131": ["iodine131", "i131"],
 "xe135": ["xenon135", "xe135"], "at209": ["astatine209", "at209"],
 "phosphorus": ["white_phosphorus", "whitephosphorus"],
 "white_phosphorus": ["white_phosphorus", "whitephosphorus"],
 "gunmetal": ["gun_metal", "gunmetal"], "weaponsteel": ["weapon_steel", "weaponsteel"],
 "graphite": ["graphite", "carbon"], "sawdust": ["wood"],
 "pc": ["polycarbonate", "pc"], "pvc": ["pvc"], "biorubber": ["biorubber", "latex"],
}
SHAPES = [("barrel_light_", "light_barrels"), ("barrel_heavy_", "heavy_barrels"),
          ("receiver_light_", "light_receivers"), ("receiver_heavy_", "heavy_receivers"),
          ("mechanism_", "gun_mechanisms"), ("stock_", "stocks"), ("grip_", "grips"),
          ("shell_", "shells"), ("pipes_", "pipes"),
          ("plate_welded_", "welded_plates"), ("plate_cast_", "cast_plates"),
          ("wire_dense_", "dense_wires"), ("wire_fine_", "wires"),
          ("ingot_", "ingots"), ("nugget_", "nuggets"), ("powder_", "dusts"),
          ("plate_", "plates"), ("billet_", "billets"), ("bolt_", "bolts"),
          ("gem_", "gems"), ("block_", "storage_blocks")]
items = {}
excluded = {}
evidence = {}

def add(item, tags, why):
    items[item] = list(dict.fromkeys(tags))
    excluded.pop(item, None)
    evidence[item] = why

# Models identify the existing material shapes; the explicit material allowlist
# prevents hot/forged/dusted/fuel/armour/intermediate variants from collapsing.
for p in sorted(MODELS.glob("*.json")):
    name = p.stem
    for prefix, shape in SHAPES:
        if not name.startswith(prefix):
            continue
        material = name[len(prefix):]
        if prefix == "powder_" and material.endswith("_tiny"):
            material = material[:-5]
            shape = "tiny_dusts"
        if material not in MATERIALS:
            excluded["hbm_ntm_rebirth:" + name] = "Dedicated state, compound, fuel, machine part or material without reviewed interchangeable identity."
            break
        # Coltan ore powder is explicitly distinct from processed coltan powder.
        # Do not treat radioactive ore variants or processing crystals as gems.
        add("hbm_ntm_rebirth:" + name,
            ["forge:" + shape + "/" + x for x in ALIASES.get(material, [material])],
            "Original OreDictManager/ModItems material identity; precise modern form, no aggregate substitution.")
        break

# Explicit source-backed names that do not use the regular shape prefixes.
for name, tags in {
 "lithium": ["ingots/lithium"], "sulfur": ["dusts/sulfur", "dusts/sulphur"],
 "niter": ["dusts/niter", "dusts/saltpeter"],
 "coke_coal": ["gems/coal_coke"], "coke_lignite": ["gems/lignite_coke"],
 "coke_petroleum": ["gems/pet_coke"],
 "powder_fire": ["dusts/red_phosphorus"],
 "powder_coltan_ore": ["dusts/coltan"],
 "powder_coltan": ["dusts/cleaned_coltan"],
 "wire_gold": ["wires/gold"],
 "nugget_mercury_tiny": ["tiny_nuggets/mercury"],
 "lignite": ["gems/lignite"],
 "powder_sawdust": ["dusts/wood", "sawdust"],
 "block_coke": ["storage_blocks/coal_coke"],
 "powder_yellowcake": ["dusts/yellowcake"],
 "powder_ash_coal": ["dusts/coal_ash"], "powder_ash_wood": ["dusts/wood_ash"],
 "powder_ash_fly": ["dusts/fly_ash"], "powder_ash_soot": ["dusts/soot"],
 "powder_ash_misc": ["dusts/misc_ash"], "powder_ash_fullerene": ["dusts/fullerene"],
}.items():
    if (MODELS / (name + ".json")).exists():
        add("hbm_ntm_rebirth:" + name, ["forge:" + t for t in tags], "Original OreDictManager explicit identity; spelling aliases preserve form.")

# x5896 is used only for these explicitly requested new nuggets, never as a
# replacement source for the general tag or machine migration.
for material in ["titanium", "copper", "tungsten", "aluminium", "boron", "sodium", "strontium", "lithium"]:
    add("hbm_ntm_rebirth:nugget_" + material,
        ["forge:nuggets/" + x for x in ALIASES.get(material, [material])],
        "User-authorized x5896 nugget migration; exact nugget form.")

# x5896's scoped nugget recipes also require these exact compound identities.
# These are intentionally NOT element tags: isotope/fuel composition stays exact.
for form in ["nugget", "ingot", "billet"]:
    for material in ["americium_fuel", "australium_lesser", "australium_greater"]:
        name = form + "_" + material
        if (MODELS / (name + ".json")).exists():
            add("hbm_ntm_rebirth:" + name, ["forge:" + {"nugget": "nuggets", "ingot": "ingots", "billet": "billets"}[form] + "/" + material],
                "Scoped x5896 nugget recipe contract; exact named compound, never generic isotope/element substitution.")
            excluded.pop("hbm_ntm_rebirth:" + name, None)

# Precise community-style extensions requested for otherwise ID-locked common
# materials. These are NOT claimed to be built-in Forge constants.
EXTENDED_VANILLA = {
 "apple": ["fruits/apples", "fruits/apple"], "iron_bars": ["bars/iron"],
 "ladder": ["ladders/wooden"], "glass_bottle": ["bottles/glass"],
 "rotten_flesh": ["rotten_flesh"], "vine": ["vines"],
 "glowstone": ["storage_blocks/glowstone"], "clay": ["storage_blocks/clay"],
 "stone_bricks": ["stone_bricks/normal"], "oak_fence": ["fences/wooden/oak"],
 "sugar_cane": ["sugar_cane"], "paper": ["paper"], "sugar": ["sugar"],
 "clay_ball": ["clay_balls"], "flint": ["gems/flint"], "bone_meal": ["dusts/bone"],
 "blaze_powder": ["dusts/blaze"],
 "snowball": ["snowballs"], "spider_eye": ["spider_eyes"],
 "cactus": ["cactus"], "pumpkin": ["pumpkins"], "melon": ["melons"],
 "cocoa_beans": ["cocoa_beans"], "bowl": ["bowls/wooden"],
 "ice": ["ices/ice"], "packed_ice": ["ices/packed"], "snow_block": ["storage_blocks/snow"],
 "smooth_stone_slab": ["slabs/smooth_stone"], "bricks": ["storage_blocks/brick"], "dirt": ["dirt/normal"],
 "bread": ["bread/wheat"], "cooked_beef": ["cooked_beef"], "chicken": ["raw_chicken"],
 "cod": ["raw_fishes/cod"], "salmon": ["raw_fishes/salmon"],
 "tropical_fish": ["raw_fishes/tropical"], "pufferfish": ["raw_fishes/pufferfish"],
 "poisonous_potato": ["crops/poisonous_potato"], "fermented_spider_eye": ["fermented_spider_eyes"],
 "brown_mushroom": ["mushrooms/brown"], "red_mushroom": ["mushrooms/red"],
 "mushroom_stew": ["stews/mushroom"], "jungle_log": ["logs/jungle"],
 "fern": ["plants/fern"], "grass": ["plants/grass"],
 "sunflower": ["flowers/sunflower"], "dandelion": ["flowers/dandelion"], "poppy": ["flowers/poppy"],
 "blue_orchid": ["flowers/blue_orchid"], "allium": ["flowers/allium"], "azure_bluet": ["flowers/azure_bluet"],
 "red_tulip": ["flowers/red_tulip"], "orange_tulip": ["flowers/orange_tulip"],
 "white_tulip": ["flowers/white_tulip"], "pink_tulip": ["flowers/pink_tulip"], "oxeye_daisy": ["flowers/oxeye_daisy"],
 "terracotta": ["terracotta/uncolored"], "brick_stairs": ["stairs/brick"], "sandstone_stairs": ["stairs/sandstone"],
 "chiseled_quartz_block": ["storage_blocks/quartz_chiseled"], "quartz_pillar": ["storage_blocks/quartz_pillar"],
 "quartz_slab": ["slabs/quartz"], "quartz_stairs": ["stairs/quartz"],
}

VANILLA = {
 "iron_ingot": "ingots/iron", "gold_ingot": "ingots/gold", "copper_ingot": "ingots/copper",
 "netherite_ingot": "ingots/netherite", "iron_nugget": "nuggets/iron", "gold_nugget": "nuggets/gold",
 "brick": "ingots/brick", "nether_brick": "ingots/nether_brick", "redstone": "dusts/redstone",
 "glowstone_dust": "dusts/glowstone", "prismarine_shard": "gems/prismarine", "prismarine_crystals": "dusts/prismarine",
 "diamond": "gems/diamond", "emerald": "gems/emerald", "lapis_lazuli": "gems/lapis", "quartz": "gems/quartz",
 "amethyst_shard": "gems/amethyst", "coal": "gems/coal", "charcoal": "gems/charcoal",
 "stick": "rods/wooden", "blaze_rod": "rods/blaze", "string": "string", "leather": "leather",
 "gunpowder": "gunpowder", "bone": "bones", "slime_ball": "slimeballs", "egg": "eggs",
 "ender_pearl": "ender_pearls", "nether_star": "nether_stars", "feather": "feathers",
 "sand": "sand/colorless", "red_sand": "sand/red", "gravel": "gravel", "netherrack": "netherrack",
 "obsidian": "obsidian", "glass": "glass/colorless", "glass_pane": "glass_panes/colorless",
 "stone": "stone", "cobblestone": "cobblestone/normal", "sandstone": "sandstone",
 "wheat": "crops/wheat", "carrot": "crops/carrot", "potato": "crops/potato", "nether_wart": "crops/nether_wart",
 "wheat_seeds": "seeds/wheat", "pumpkin_seeds": "seeds/pumpkin", "melon_seeds": "seeds/melon", "beetroot_seeds": "seeds/beetroot",
 "iron_block": "storage_blocks/iron", "gold_block": "storage_blocks/gold", "copper_block": "storage_blocks/copper",
 "diamond_block": "storage_blocks/diamond", "emerald_block": "storage_blocks/emerald", "lapis_block": "storage_blocks/lapis",
 "quartz_block": "storage_blocks/quartz", "redstone_block": "storage_blocks/redstone", "coal_block": "storage_blocks/coal",
 "netherite_block": "storage_blocks/netherite", "amethyst_block": "storage_blocks/amethyst",
 "raw_iron": "raw_materials/iron", "raw_gold": "raw_materials/gold", "raw_copper": "raw_materials/copper",
 # Community conventions used where Forge itself has no dedicated constant.
 "paper": "paper", "sugar": "sugar", "clay_ball": "clay_balls", "flint": "gems/flint",
 "sugar_cane": "sugar_cane", "bone_meal": "dusts/bone", "blaze_powder": "dusts/blaze",
}
for name, tag in VANILLA.items():
    add("minecraft:" + name, ["forge:" + tag], "Forge 1.20.1 Tags.Items or established material-form convention; original vanilla identity.")
for name, tags in EXTENDED_VANILLA.items():
    add("minecraft:" + name, ["forge:" + tag for tag in tags],
        "Explicit modern common-material extension requested by user; precise identity, not a Forge built-in constant.")
for color in "white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black".split():
    add("minecraft:" + color + "_terracotta", ["forge:terracotta/" + color],
        "Exact color-preserving terracotta material extension; no mixing of differently yielded or coloured blocks.")
    add("minecraft:" + color + "_wool", ["forge:wool/" + color],
        "Explicit colour-preserving wool compatibility extension; never replace a red-wool requirement with aggregate wool.")
    add("minecraft:" + color + "_dye", ["forge:dyes/" + color], "Forge 1.20.1 colour-specific dye tag; never aggregate dyes.")
    add("minecraft:" + color + "_stained_glass", ["forge:glass/" + color], "Forge 1.20.1 colour-specific glass tag.")
    add("minecraft:" + color + "_stained_glass_pane", ["forge:glass_panes/" + color], "Forge 1.20.1 colour-specific pane tag.")

# Parent reviewed the standard vanilla ore processing contracts: ordinary and
# deepslate variants have the same output/count/timing. HBM host/scorched/nether
# variants stay protected and are not blanket-converted.
for material in ["iron", "gold", "copper", "diamond", "emerald", "redstone", "lapis", "coal"]:
    for prefix in ["", "deepslate_"]:
        add("minecraft:" + prefix + material + "_ore", ["forge:ores/" + material],
            "Reviewed ordinary/deepslate vanilla ore processing has identical output contract; explicit common-tag modernization.")
add("minecraft:nether_quartz_ore", ["forge:ores/quartz"],
    "Vanilla nether quartz ore common-material input; HBM special host ores remain precise.")

# Keep crystal enrichment forms separate; matching a generic gem would bypass
# their machine-processing contract. Ores are recipe-context dependent because
# scorched, nether and host variants can have distinct processing yields.
for p in MODELS.glob("*.json"):
    if p.stem.startswith(("ore_", "deepslate_ore_", "crystal_", "rod_")):
        excluded["hbm_ntm_rebirth:" + p.stem] = "Ore host/yield, enriched crystal or nuclear rod identity requires recipe-specific review; no blanket generic conversion."

# Two reviewed ordinary ore identities, not a blanket ore-host conversion.
# Original OreDictManager: TH232 has Thorium232/Th232/Thorium names and
# registers ore_thorium; KNO is Saltpeter and registers ore_niter. Existing
# modern precise ore tags already include the corresponding deepslate blocks.
# Thorium ordinary/deepslate furnace defaults have identical output/count,
# experience and duration; neither nether nor scorched hosts are included.
for material, spellings in [("thorium", ["thorium232", "th232", "thorium"]),
                            ("niter", ["saltpeter", "niter"])]:
    for prefix in ["", "deepslate_"]:
        add("hbm_ntm_rebirth:" + prefix + "ore_" + material,
            ["forge:ores/" + name for name in spellings],
            "Original OreDictManager TH232/KNO exact ore identity; reviewed modern ordinary/deepslate pair and precise source-name aliases, no special host widening.")

# Existing tag ingredients must gain the same alternatives as converted IDs.
# Include legacy spellings already present in the port, without widening
# isotope tags into natural-element or aggregate families.
tag_aliases = {}
for tags in items.values():
    if len(tags) > 1:
        for tag in tags:
            tag_aliases[tag] = tags
for shape in ["ingots", "dusts", "nuggets", "plates", "billets", "storage_blocks"]:
    for old, canonical in [("cdalloy", "cd_alloy"), ("tcalloy", "tc_alloy"), ("cmb_steel", "combine_steel")]:
        tags = ["forge:" + shape + "/" + canonical, "forge:" + shape + "/" + old]
        for tag in tags:
            if any(tag in group for group in items.values()):
                for alias in tags:
                    tag_aliases[alias] = tags
# All protected material forms carry an auditable reason instead of a vague
# catch-all classification. These stay exact unless a later scoped migration
# supplies a reviewed common-material identity.
for item in list(excluded):
    name = item.split(":", 1)[1]
    if name.startswith(("ore_", "deepslate_ore_")):
        reason = "Ore host, dimension, purity or scorched state can change machine yields; review each recipe rather than collapsing to generic ore material."
    elif name.startswith("crystal_"):
        reason = "HBM enriched/processing crystal; not interchangeable with ordinary gems or dust of that element."
    elif name.startswith("rod_"):
        reason = "Nuclear rod assembly carrying reactor type, fuel composition, depletion or size; not a generic rod material."
    elif any(word in name for word in ["_fuel", "_hes", "_les", "_mox", "_po210be", "_pu238be", "_ra226be", "_zfb_", "_uzh", "nuclear_waste", "flashlead", "balefire_gold"]):
        reason = "Specific reactor fuel, isotopic blend or processed nuclear compound; elemental tags would erase composition."
    elif any(word in name for word in ["_hot", "_forged", "_dusted", "_impure_", "_mix", "_ready"]):
        reason = "Processing intermediate with thermal, forging, impurity or mixture state; preserve exact input and progression."
    elif name.startswith(("plate_armor_", "plate_fuel_", "ingot_metal_", "block_cap_")):
        reason = "Dedicated armor/fuel plate or assembled machine/container part, not a raw material form."
    elif name.startswith("block_"):
        reason = "Dedicated terrain, waste, molten, cluster, scrap or composite block; not a reviewed nine-ingot storage block."
    elif name in ["ingot_c4", "block_c4", "ingot_semtex", "block_semtex", "powder_power", "powder_spark_mix", "powder_magic", "powder_poison", "powder_balefire", "ingot_smore", "block_smore", "plate_paa", "plate_mixed", "gem_rad", "bolt_spike", "ingot_mud", "billet_yharonite"]:
        reason = "Dedicated HBM explosive, magical compound, food, waste, weapon part or special material; no generic substitute contract."
    else:
        reason = "Specific HBM compound or part without a standard interchangeable material identity; retained exact pending source-specific classification."
    excluded[item] = reason
# Exact new aliases are deliberately added to tags rather than changing old
# broad tags; coarse legacy aliases must never become replacement inputs.
CATALOGUE.parent.mkdir(parents=True, exist_ok=True)


# This only appends reviewed identities to existing tags. It never sets replace
# or removes another mod/datapack's entries. The Java provider does the same.
changed = 0
# Close overlapping aliases before serializing; a second normalization pass
# must produce exactly the same ingredient as the first.
changed_aliases = True
while changed_aliases:
    changed_aliases = False
    for tag, group in list(tag_aliases.items()):
        merged = set(group)
        for alias in group:
            merged.update(tag_aliases.get(alias, []))
        closed = sorted(merged)
        for alias in closed:
            if tag_aliases.get(alias) != closed:
                tag_aliases[alias] = closed
                changed_aliases = True
for item, group in list(items.items()):
    closed = set(group)
    for tag in group:
        closed.update(tag_aliases.get(tag, []))
    items[item] = sorted(closed)
# Re-write with the closed equivalence classes.
CATALOGUE.write_text(json.dumps({"schema_version": 1, "items": dict(sorted(items.items())),
    "tag_aliases": dict(sorted(tag_aliases.items())), "evidence": dict(sorted(evidence.items())),
    "excluded": dict(sorted(excluded.items()))}, indent=2) + "\n", encoding="utf-8")
for item, tags in items.items():
    # Populate the standard aggregate for discovery only; recipes use precise
    # children. This mirrors MekanismTagProvider.addProcessedResources.
    all_tags = list(tags)
    for tag in tags:
        namespace, path = tag.split(":", 1)
        if "/" in path:
            all_tags.append(namespace + ":" + path.split("/", 1)[0])
    for tag in dict.fromkeys(all_tags):
        namespace, path = tag.split(":", 1)
        target = DATA / namespace / "tags/items" / (path + ".json")
        d = json.loads(target.read_text(encoding="utf-8-sig")) if target.exists() else {"replace": False, "values": []}
        if item not in d["values"]:
            d["values"].append(item)
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(json.dumps(d, indent=2) + "\n", encoding="utf-8")
            changed += 1
print(f"Catalogue: {len(items)} exact items; {len(excluded)} protected special forms; {changed} tag files updated")
