#!/usr/bin/env python3
"""Check shipped EN/ZH catalogs and translation references without starting Minecraft."""
from pathlib import Path
import argparse
import collections
import json
import re
import sys

ROOT = Path(__file__).resolve().parents[2]
NAMESPACE = 'hbm_ntm_rebirth'
LITERAL = r'"(?:\\.|[^"\\])*"'
TOKEN = re.compile(LITERAL + r"|'(?:\\.|[^'\\])*'|//[^\n]*|/\*[\s\S]*?\*/|[^\s]")
ALLOWED_QUESTION_TEXT = {
    'advancements.hbm_ntm_rebirth.c20_5.description',
    'item.hbm_ntm_rebirth.syringe_mkunicorn.desc.0',
    'gun.make.UNKNOWN',
}
PRESERVED_ENGLISH_NAMES = {
    'tooltip.hbm_ntm_rebirth.bobblehead.vt',  # Vault-Tec attribution.
    'tooltip.hbm_ntm_rebirth.bobblehead.bluehat',  # Contributor's handle.
    'tooltip.hbm_ntm_rebirth.plushie.numbernine',
    'item.hbm_ntm_rebirth.reer_graar',
    'gun.make.CUBE',  # Source game title.
}


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError('Duplicate language key: ' + key)
        result[key] = value
    return result


def read_json(path):
    return json.loads(path.read_text(encoding='utf-8-sig'), object_pairs_hook=unique_object)


def signature(value):
    result = []
    sequential = 0
    for match in re.finditer(r'%(?:(\d+)\$)?([A-Za-z%])', value):
        if match[2] == '%':
            continue
        sequential += 1
        result.append((int(match[1]) if match[1] else sequential, match[2]))
    return sorted(result)


def decode(value):
    return json.loads(value.replace("\\'", "'"))


def visible_words(value):
    # Units, formatting codes and model/resource IDs are not translatable prose.
    if value == 'N/A':
        return True
    text = re.sub(r'%s|%%|§.', '', value)
    if re.fullmatch(r'[\w./:]+', text) and re.search(r'[./:_]', text):
        return False
    words = re.findall('[A-Za-z]+', text)
    units = {'HE', 'KHE', 'MHE', 'TU', 'HU', 'KyU', 'RAD', 'mDRX', 'DRX', 'HP', 'DT', 'PU', 'RF', 'FE',
             'mB', 'mb', 'MB', 'KB', 'kB', 'ms', 's', 't', 'min', 'Hz', 'MHz', 'GHz', 'mSv',
             'kcal', 'x', 'X', 'Y', 'Z', 'ID', 'NBT', 'LSHIFT', 'LALT', 'LCTRL'}
    return any(len(word) > 1 and word not in units for word in words)


def audit():
    languages = {locale: read_json(ROOT / 'src/main/resources/assets' / NAMESPACE / 'lang' / (locale + '.json'))
                 for locale in ('en_us', 'zh_cn')}
    english, chinese = languages.values()
    errors = []
    checked = collections.Counter()
    for locale, entries in languages.items():
        for key, value in entries.items():
            if not isinstance(value, str) or not value.strip():
                errors.append(f'{locale}: empty or invalid value: {key}')
                continue
            if '\ufffd' in value or '\x00' in value:
                errors.append(f'{locale}: damaged encoding: {key}')
            if re.search(r'%(?:\d+\$)?[a-zA-Z]', value) and any(kind != 's' for _, kind in signature(value)):
                errors.append(f'{locale}: unsupported Component format: {key}')
            if locale == 'zh_cn' and '?' in value and key not in ALLOWED_QUESTION_TEXT:
                if re.search(r'\?{2,}', value) or re.search(r'\?[^\u3400-\u9fff]*$', value) and not re.search('[\u3400-\u9fff]', value):
                    errors.append(f'{locale}: possible question-mark encoding loss: {key}')
            if (locale == 'zh_cn' and key not in PRESERVED_ENGLISH_NAMES
                    and not re.search('[\u3400-\u9fff]', value)
                    and len(re.findall('[A-Za-z]{3,}', value)) >= 2 and visible_words(value)):
                errors.append('Untranslated Chinese prose: ' + key)
    for key in sorted(set(english) ^ set(chinese)):
        errors.append('Locale key mismatch: ' + key)
    for key in set(english) & set(chinese):
        if signature(english[key]) != signature(chinese[key]):
            errors.append('Format argument mismatch: ' + key)

    def require(key, origin, *, block_item=False):
        checked[origin] += 1
        if key.startswith(('item.minecraft.', 'key.keyboard.', 'key.mouse.')):
            return
        if key in english:
            return
        if block_item and key.replace('item.', 'block.', 1) in english:
            return
        errors.append(origin + ': missing ' + key)

    java = ROOT / 'src/main/java'
    sources = {}
    for path in java.rglob('*.java'):
        if any(part in ('gametest', 'datagen') for part in path.parts):
            continue
        text = path.read_text(encoding='utf-8')
        # Comments are excluded; quoted strings remain opaque.
        code = re.sub(LITERAL + r"|'(?:\\.|[^'\\])*'|//[^\n]*|/\*[\s\S]*?\*/",
                      lambda match: '\n' * match[0].count('\n') if match[0].startswith(('//', '/*')) else match[0], text)
        sources[path.relative_to(java).as_posix()] = code
        for match in re.finditer(r'(?:translatable(?:WithFallback)?|I18n\.get|I18nUtil\.resolveKey|translateToLocal(?:Formatted)?)\s*\(\s*(' + LITERAL + ')', code):
            after = code[match.end():].lstrip()
            if after.startswith('+'):
                continue
            key = decode(match[1])
            require(key, 'literal translation reference')
        # Flag prose passed directly to Component.literal. Magic vanilla entity names
        # are behavior triggers and must remain literals.
        for match in re.finditer(r'Component\.literal\(\s*(' + LITERAL + ')', code):
            value = decode(match[1])
            if value in ('jeb_', 'Dinnerbone', 'Grumm'):
                continue
            if visible_words(value):
                errors.append(f'Hardcoded visible literal: {path.relative_to(ROOT)}: {value}')

        # Display keys also travel through constructor fields, switch arms and
        # helper arguments, rather than direct translatable(...) calls.
        for key in re.findall(r'"(display\.' + NAMESPACE + r'\.[\w.]+)"', code):
            if not key.endswith('.'):
                require(key, 'indirect display key')

    def source(name):
        return sources[name]

    def enum_names(code, enum):
        body = code.split('enum ' + enum, 1)[1].split('{', 1)[1]
        # Only the constants, never constructors/methods or subsequent enums.
        body = body.split(';', 1)[0].split('}', 1)[0]
        result, depth, expecting_name = [], 0, True
        for match in TOKEN.finditer(body):
            token = match[0]
            if token in ('(', '[', '{'):
                depth += 1
            elif token in (')', ']', '}'):
                depth -= 1
            elif depth == 0 and token == ',':
                expecting_name = True
            elif depth == 0 and expecting_name:
                # TOKEN emits identifiers one character at a time; read the name
                # from its source offset, then ignore the remaining characters.
                name = re.match(r'[A-Z][A-Z0-9_]*', body[match.start():])
                if name:
                    result.append(name[0])
                expecting_name = False
        return result

    for helper in ('RBMKTooltipText', 'RBMKTerminalText'):
        code = source('com/hbm/ntm/neutron/' + helper + '.java')
        prefix = re.search(r'String PREFIX = "([^"]+)"', code)[1]
        for suffix in re.findall(r'PREFIX\s*\+\s*"([\w.]+)"', code):
            if not suffix.endswith('.'):
                require(prefix + suffix, 'indirect display helper')

    registry = source('com/hbm/ntm/neutron/RBMKFuelRodRegistry.java')
    for rod in re.findall(r'add\(entries,\s*"([^"]+)"', registry):
        require('display.' + NAMESPACE + '.rbmk.fuel.' + rod, 'RBMK fuel full name')
    runtime = source('com/hbm/ntm/neutron/RBMKFuelRodRuntime.java')
    for function in enum_names(runtime, 'BurnFunction'):
        require('display.' + NAMESPACE + '.rbmk.function.' + function.lower(), 'RBMK reaction function')
    helper = source('com/hbm/ntm/neutron/RBMKTooltipText.java')
    depletion_count = int(re.search(r'depletion < (\d+)', helper)[1])
    for depletion in range(depletion_count):
        require('display.' + NAMESPACE + '.rbmk.depletion.' + str(depletion), 'RBMK pellet depletion')
    planner = source('com/hbm/ntm/neutron/RBMKItemPlanner.java')
    for suffix in set(re.findall(r'prefix\s*\+\s*"([A-Za-z]+)"', planner)):
        for prefix in ('trait.rbmk.', 'trait.rbmx.'):
            require(prefix + suffix, 'RBMK dynamic trait')

    # Shapes use their first ore prefix (WIRE -> wireFine), not field names.
    shapes = source('com/hbm/inventory/material/MaterialShapes.java')
    shape_names = dict(re.findall(r'MaterialShapes (\w+) = new MaterialShapes\([^;]*?,\s*"([^"]+)"', shapes))
    molds = source('com/hbm/ntm/item/FoundryMoldItem.java')
    for shape in set(re.findall(r'new MoldShape\(\d+,\s*\d+,\s*"[^"]+",\s*MaterialShapes\.(\w+)', molds)):
        require('shape.' + shape_names[shape], 'foundry shape title')
    for name in re.findall(r'new MoldMapped\(\d+,\s*\d+,\s*"([^"]+)"', molds):
        require('shape.' + name, 'foundry mapped mold title')
    materials = source('com/hbm/inventory/material/Mats.java')
    for name in re.findall(r'NTMMaterial MAT_\w+ = \w+\([^;]*?,\s*"([^"]+)"', materials):
        require('hbmmat.' + name.lower(), 'material display name')

    bedrock = source('com/hbm/ntm/item/BedrockOreItem.java')
    types = bedrock.split('enum BedrockOreType', 1)[1].split(';', 1)[0]
    for suffix in re.findall(r'^\s*[A-Z_]+\("([a-z]+)"', types, re.M):
        require(f'item.{NAMESPACE}.bedrock_ore.type.{suffix}.name', 'bedrock ore type')
    for grade in enum_names(bedrock, 'BedrockOreGrade'):
        require(f'item.{NAMESPACE}.bedrock_ore.grade.{grade.lower()}.name', 'bedrock ore grade')
    for trait in enum_names(bedrock, 'ProcessingTrait'):
        require(f'item.{NAMESPACE}.bedrock_ore.trait.{trait.lower()}', 'bedrock ore trait')

    terminal = source('com/hbm/ntm/neutron/RBMKPanelScreenPlanner.java')
    terminal_display = source('com/hbm/ntm/neutron/RBMKTerminalText.java')
    for label in re.findall(r'new HelpLine\((' + LITERAL + ')', terminal):
        if label not in terminal_display:
            errors.append('Unmapped terminal help: ' + decode(label))

    for filename, enum, prefix in [
        ('com/hbm/ntm/energy/HbmEnergyReceiver.java', 'ConnectionPriority', 'priority.'),
        ('com/hbm/ntm/neutron/RBMKConsolePlanner.java', 'ColumnType', 'rbmk.column.'),
        ('com/hbm/ntm/sound/LegacySirenTrack.java', 'SoundType', 'siren.type.'),
        ('com/hbm/ntm/pollution/PollutionType.java', 'PollutionType', 'pollution.type.'),
        ('com/hbm/ntm/blockentity/FluidPipeAnchorBlockEntity.java', 'LinkResult', 'fluid_anchor.'),
    ]:
        for name in enum_names(source(filename), enum):
            require('display.' + NAMESPACE + '.' + prefix + name.lower(), 'enum display name')
    for rod in enum_names(source('com/hbm/ntm/item/Mk2PileRodItem.java'), 'RodType'):
        for suffix in ('', '.desc'):
            key = f'item.{NAMESPACE}.pile_rod.{rod.lower()}{suffix}'
            require(key, 'MK2 Pile rod variant')
            if key in chinese and not re.search('[\u3400-\u9fff]', chinese[key]):
                errors.append('Untranslated Chinese Pile rod: ' + key)
    warning = source('com/hbm/ntm/block/LegacyWritingBlock.java')
    for line in range(int(re.search(r'WARNING_LINES = (\d+)', warning)[1])):
        require(f'display.{NAMESPACE}.writing.{line}', 'warning inscription line')
    for direction in ('up', 'down', 'north', 'south', 'west', 'east'):
        require('display.' + NAMESPACE + '.direction.' + direction, 'vanilla direction display')
    for grade in ('low', 'medium', 'high', 'aviation', 'gaseous'):
        require('hbmfluid.trait.fuel.' + grade, 'piston fuel grade')
    waste = source('com/hbm/ntm/item/NuclearWasteItem.java')
    for array in re.findall(r'String\[\] (?:LONG|SHORT)_NAMES = \{([\s\S]*?)\};', waste):
        for name in re.findall(r'"([^"]+)"', array):
            require('display.' + NAMESPACE + '.waste.' + name.lower().replace('-', ''), 'waste isotope display')
    containers = source('com/hbm/ntm/fluid/HbmFluidContainerRules.java').split('enum ContainerKind', 1)[1].split(';', 1)[0]
    for empty, full in re.findall(r'\("([^"]+)", "([^"]+)"\)', containers):
        for name in (empty, full):
            require(f'item.{NAMESPACE}.{name}', 'fluid container name')
    registrations = source('com/hbm/ntm/registry/ModItems.java')
    for name, count in re.findall(r'new SingularityItem\(new Item.Properties\(\).stacksTo\(1\), "([^"]+)", (\d+)', registrations):
        for line in range(1, int(count) + 1):
            require(f'item.{NAMESPACE}.{name}.desc.{line}', 'singularity description')

    # Block items can have many metadata names even when only one block ID is
    # registered. Read each serialized suffix from its actual variant carrier.
    for carrier, prefix in [
        ('LegacyBasaltOreBlock', 'ore_basalt_'), ('LegacyCokeBlock', 'block_coke.'),
        ('ConcreteColoredBlock', 'concrete_colored.'), ('ConcreteColoredExtBlock', 'concrete_colored_ext.'),
        ('LegacyWoodStructureBlock', 'wood_structure.'),
    ]:
        enum = source('com/hbm/ntm/block/' + carrier + '.java').split('enum Variant', 1)[1].split(';', 1)[0]
        for suffix in re.findall(r'\b[A-Z_]+\("([a-z_]+)"', enum):
            require(f'block.{NAMESPACE}.{prefix}{suffix}', 'block metadata name')
    block_registrations = source('com/hbm/ntm/registry/ModBlocks.java')
    for name, count in re.findall(r'= legacyMultiSlab\("([^"]+)", (\d+),', block_registrations):
        for variant in range(int(count)):
            require(f'block.{NAMESPACE}.{name}.{variant}', 'slab metadata name')
    plate = source('com/hbm/ntm/block/PlatemetalBlock.java')
    for suffix in re.findall(r'"([a-z_]+)"', plate.split('VARIANT_NAMES = {', 1)[1].split('}', 1)[0]):
        require(f'block.{NAMESPACE}.platemetal.{suffix}', 'plate metadata name')
    for suffix in ('desert', 'woodland'):
        require(f'block.{NAMESPACE}.stone_biome.{suffix}', 'biome stone metadata name')
    for suffix in ('large', 'small'):
        require(f'block.{NAMESPACE}.vinyl_tile.{suffix}', 'vinyl metadata name')
    lightstone = re.search(r'new LegacyStateBlockItem\([^;]*?LegacyLightstoneBlock\.VARIANT, (\d+)', block_registrations)
    for variant in range(int(lightstone[1])):
        require(f'block.{NAMESPACE}.lightstone.{variant}', 'lightstone metadata name')

    conserve = source('com/hbm/ntm/item/LegacyConserveItem.java').split('enum Type', 1)[1].split(';', 1)[0]
    for name, args in re.findall(r'\b[A-Z_]+\(\d+, "([a-z_]+)", ([^)]*)\)', conserve):
        extra = args.split(',')
        count = int(extra[2]) if len(extra) > 2 else 1
        require(f'item.{NAMESPACE}.{name}', 'canned food name')
        for line in range(count):
            require(f'item.{NAMESPACE}.{name}.desc.{line}', 'canned food description')

    for name, code in sources.items():
        if name.endswith(('Mk2PileBrickBlock.java', 'Mk2PileStructureBlock.java', 'Mk2PileCoreBlockEntity.java')):
            # Marker labels are serialized as strings, then translated on the
            # client by HbmOverheadMarkers; direct component checks miss them.
            for key in re.findall(r'"(text\.' + NAMESPACE + r'\.[a-f0-9]+)"', code):
                require(key, 'Pile assembly marker')
            for literal in re.findall(r'sendError\([^;\n]*,\s*(' + LITERAL + r')\)', code):
                label = decode(literal)
                if not label.startswith('text.' + NAMESPACE + '.'):
                    errors.append('Untranslated assembly marker: ' + name + ': ' + label)
        for call in re.findall(r'Component\.literal\([^\n;]*(?:\.name\(\)|pretty\()', code):
            # Radar records carry arbitrary entity/player names; name() is not
            # an enum accessor and the caller supplies a translation resolver.
            if name != 'com/hbm/ntm/api/entity/RadarScreenTooltipProfile.java':
                errors.append('Untranslated enum display: ' + name + ': ' + call)
        for key in re.findall(r'appendLegacy(?:Wire|Gold)Tooltip\(\w+,\s*"([^"]+)"', code):
            require(key, 'wire tooltip argument')
        if '/client/' in name:
            for value in re.findall(r'drawString\(\s*font,\s*(' + LITERAL + ')', code):
                if visible_words(decode(value)):
                    errors.append('Hardcoded drawn text: ' + name + ': ' + decode(value))
    for key, value in chinese.items():
        if key.startswith('text.' + NAMESPACE + '.'):
            for label in re.findall(r'(?<![%\w])([A-Za-z][A-Za-z0-9_]*)=', value):
                if label not in {'Forge', 'ID'}:
                    errors.append('Untranslated Chinese template field: ' + key + ': ' + label)

    for category, file in [('item', 'ModItems'), ('block', 'ModBlocks'), ('entity', 'ModEntityTypes'), ('effect', 'ModEffects')]:
        text = (java / 'com/hbm/ntm/registry' / (file + '.java')).read_text(encoding='utf-8')
        identifiers = set(re.findall(r'(?:RegistryObject<[^>]+>|\bvar)\s+\w+\s*=\s*[\w.]+\(\s*"([a-z0-9_]+)"', text))
        if category == 'entity':
            identifiers.update(re.findall(r'\bregister\(\s*"([a-z0-9_]+)"', text))
        if category == 'item':
            for match in re.finditer(r'public static final List<RegistryObject<Item>>\s+\w+\s*=\s*\w+\(([\s\S]*?)\);', text):
                identifiers.update(re.findall(r'"([a-z0-9_]+)"', match[1]))
            for family, name in re.findall(r'\b(test|generic|special|caliber)\("([a-z0-9_]+)",\s*\d+', text):
                require(f'item.weapon_mod_{family}.{name}.name', 'weapon metadata name')
        for name in identifiers:
            require(f'{category}.{NAMESPACE}.{name}', category + ' registry name', block_item=category == 'item')

    text = (java / 'com/hbm/ntm/fluid/HbmFluids.java').read_text(encoding='utf-8')
    for name in set(re.findall(r'FluidType\s+\w+\s*=\s*register\("([A-Z0-9_]+)"', text)):
        require('hbmfluid.' + name.lower(), 'fluid name')
    text = (java / 'com/hbm/ntm/client/HbmClientKeybinds.java').read_text(encoding='utf-8')
    for name in re.findall(r'(?:key|mouse)\(HbmKeybind\.\w+, "([a-z_]+)"', text):
        require(f'key.{NAMESPACE}.{name}', 'key binding')
    require('key.categories.' + NAMESPACE, 'key binding category')

    for path in (ROOT / 'src/main/resources/data' / NAMESPACE / 'recipes').rglob('*.json'):
        entry = read_json(path)
        if entry.get('custom_localization') or entry.get('named'):
            require(entry.get('internal_name', entry.get('name')), 'named recipe')
        for field in ('name_wrapper', 'nameWrapper', 'auto_switch_group', 'autoSwitchGroup'):
            if field in entry:
                require(entry[field], 'recipe display wrapper')
    sounds = read_json(ROOT / 'src/main/resources/assets' / NAMESPACE / 'sounds.json')
    for sound in sounds.values():
        if sound.get('subtitle'):
            require(sound['subtitle'], 'sound subtitle')

    # All shipped text pages have independent EN/ZH maps, rather than lang keys.
    assets = ROOT / 'src/main/resources/assets' / NAMESPACE
    for path in (assets / 'manual').rglob('*.json'):
        page = read_json(path)
        for field in ('title', 'content'):
            values = page.get(field, {})
            for locale in languages:
                checked['F1 localized page field'] += 1
                value = values.get(locale)
                if not isinstance(value, str) or not value.strip():
                    errors.append(f'Missing F1 {field}.{locale}: {path.relative_to(ROOT)}')
                elif '\ufffd' in value or re.search(r'\?{3,}', value):
                    errors.append(f'Damaged F1 {field}.{locale}: {path.relative_to(ROOT)}')
                elif field == 'content' and locale == 'zh_cn' and not re.search('[\u3400-\u9fff]', value):
                    errors.append(f'Untranslated F1 Chinese content: {path.relative_to(ROOT)}')
    def resource_components(value, origin):
        if isinstance(value, dict):
            if isinstance(value.get('translate'), str):
                key = value['translate']
                if not key.startswith(('item.minecraft.', 'block.minecraft.', 'key.keyboard.')):
                    require(key, origin)
            for child in value.values():
                resource_components(child, origin)
        elif isinstance(value, list):
            for child in value:
                resource_components(child, origin)
    for folder, origin in [(assets / 'tutorials', 'F1 scene translation'),
                           (ROOT / 'src/main/resources/data' / NAMESPACE / 'advancements', 'advancement translation')]:
        for path in folder.rglob('*.json'):
            resource_components(read_json(path), origin)
    resource_components(read_json(ROOT / 'src/main/resources/pack.mcmeta'), 'built-in resource pack metadata')
    for path in (assets / 'tutorials').glob('*.json'):
        tutorial = read_json(path)
        if 'title' in tutorial:
            require(tutorial['title'], 'F1 tutorial title')
            for key in tutorial.get('see_also', []):
                require(key, 'F1 related tutorial title')

    for path in (ROOT / 'src/main/resources/data' / NAMESPACE / 'damage_type').glob('*.json'):
        name = read_json(path)['message_id']
        if name == 'player':  # Supplied by vanilla.
            continue
        for suffix in ('', '.player', '.item'):
            require('death.attack.' + name + suffix, 'death message')

    for family, names, suffixes in [
        ('drone.', ('patrol', 'patrol_chunkloading', 'patrol_express', 'patrol_express_chunkloading', 'request'), ('.name', '.desc')),
        ('pile_rod.', ('ra226be', 'po210be', 'zr', 'nu', 'pu239', 'rgp', 'waste'), ('', '.desc')),
    ]:
        for name in names:
            for suffix in suffixes:
                require(f'item.{NAMESPACE}.{family}{name}{suffix}', 'dynamic item variant')

    report = {'language_keys': {loc: len(entries) for loc, entries in languages.items()},
              'checks': dict(checked), 'errors': sorted(set(errors))}
    return report


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', type=Path, help='Optional JSON report path')
    args = parser.parse_args()
    result = audit()
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    print(json.dumps(result, ensure_ascii=False, indent=2))
    sys.exit(bool(result['errors']))
