"""Build short positional M2 action sounds using only the mod's existing recordings.
Run in Blender's Python environment for aud and numpy. Times are in milliseconds.
"""
from functools import lru_cache
from pathlib import Path

import aud
import numpy as np


ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/hbm_ntm_rebirth/sounds"
OUT = ROOT / "weapon/reload"
RATE = 44100


def sample(ms):
    return round(ms * RATE / 1000)


@lru_cache(None)
def source(name):
    path = ROOT / name if "/" in name else OUT / name
    return aud.Sound.file(str(path.with_suffix(".ogg"))).resample(RATE, 3).data().mean(axis=1)


def mix(name, length, events):
    wave = np.zeros(sample(length))
    for at, clip, start, duration, pitch, amplitude in events:
        raw = source(clip)
        count = min(sample(duration), len(wave) - sample(at))
        y = np.interp(sample(start) + np.arange(count) * pitch, np.arange(len(raw)), raw, right=0)
        y *= amplitude / max(.01, abs(y).max())
        # Avoid clicks at the cut points while retaining metal transients.
        fade = min(sample(24), count // 3)
        y[:24] *= np.linspace(0, 1, 24)
        y[-fade:] *= np.linspace(1, 0, fade)
        wave[sample(at):sample(at) + count] += y
    wave = np.tanh(wave * 1.65)
    if name != "cycle":
        # Remove DC and handling rumble from the layered cuts. A zero-phase
        # rolloff leaves all of the contact times where the animation put them.
        hz = np.fft.rfftfreq(len(wave), d=1 / RATE)
        wave = np.fft.irfft(np.fft.rfft(wave) * (hz**2 / (hz**2 + 23**2)), n=len(wave))
        wave[:128] *= np.linspace(0, 1, 128)
        wave[-128:] *= np.linspace(1, 0, 128)
    wave *= .82 / abs(wave).max()
    path = OUT / ("m2_" + name + ".ogg")
    sound = aud.Sound.buffer(wave.astype(np.float32).reshape((-1, 1)), RATE)
    sound.write(str(path), RATE, 1, aud.FORMAT_FLOAT32, aud.CONTAINER_OGG, aud.CODEC_VORBIS, 112000, 4096)
    check = aud.Sound.file(str(path)).data()
    print(name, len(check), check.shape[1], round(float(abs(check).max()), 3), round(float((check**2).mean()**.5), 3))
    assert check.shape[1] == 1 and abs(check).max() < 1 and abs(len(check) - len(wave)) < 2048


def belt(times):
    # Each cartridge excites the steel guide as well as the brass. Keep individual
    # transients at normal length even when the spacing between links changes.
    taps = []
    for i, (at, strength) in enumerate(times):
        pitch = (.89, .76, 1.06, .82, .93, .72, .96)[i % 7]
        taps.extend([
            (at - 9, "weapon/casing/medium" + str(1 + i % 3), 7, 125, pitch, .34 * strength),
            (at, "block/platemetal_bar3", 0, 127, .74 / pitch, .23 * strength),
            (at + 11, "close_click", 59, 65, .90 / pitch, .16 * strength),
            (at + 21, "weapon/casing/small" + str(3 - i % 3), 0, 70, .97 * pitch, .12 * strength),
        ])
    return taps


# Times below are offsets from each Sedna cue, not from the start of the reload.
# The links pass the guide at successive tenths of mean Round_00..09 travel in
# Box space. Both reloads now play the shared load at approximately 40 fps.
# BELT 08, frames 701..731, tick 17 on the connected-belt reload only.
mix("withdraw", 843, [
    (0, "mag_remove", 0, 305, .94, .40),
    (125, "revolver_spin", 143, 466, .71, .15),
    (268, "insert_canister", 75, 265, .82, .23),
    (550, "mag_small_remove", 180, 200, .92, .19),
    (649, "impact2", 27, 194, .97, .29),
    (690, "insert_canister", 244, 150, .94, .38),
] + belt([(98, .69), (181, .80), (244, .92), (299, .80), (348, 1),
          (396, .89), (445, .97), (499, .73), (562, .92), (646, .80)]))

# BELT 07, frames 353..391, ticks 69/82. Include the short lead-in from
# the preceding whole tick, then seat the front of the belt under the cover.
mix("thread", 1065, [
    (0, "mag_small_remove", 0, 308, .88, .29),
    (216, "mag_remove", 17, 210, .79, .21),
    (295, "revolver_spin", 120, 477, .74, .13),
    (464, "insert_canister", 108, 263, .94, .23),
    (716, "mag_insert", 27, 318, .86, .50),
    (894, "weapon/foley/gun_whack2", 0, 164, .82, .26),
    (939, "close_click", 57, 126, .82, .43),
] + belt([(149, .74), (255, .79), (334, .92), (403, .82), (466, .85),
          (526, .99), (589, .81), (658, .97), (737, .68), (842, .62)]))

# The weapon lifts first. Latch release and bipod deployment have their
# own game events so they can be skipped when the draw is interrupted.
mix("equip", 505, [
    (0, "turret/howard_reload", 12, 500, .98, .40),
    (3, "mag_small_remove", 34, 358, .84, .44),
    (30, "weapon/c_swing", 3, 322, .92, .17),
    (149, "weapon/foley/gun_whack", 18, 284, .85, .37),
    (201, "block/platemetal_bar3", 0, 250, .92, .20),
    (284, "mag_remove", 53, 212, 1.05, .29),
])

# Tick 16. The swing stops at frame 45, struts lock near 53, feet at 60.
mix("bipod", 678, [
    (0, "shotgun_cock_open", 63, 206, .85, .45),
    (36, "impact2", 0, 348, .85, .40),
    (108, "block/platemetal_bar3", 0, 256, .77, .44),
    (161, "insert_canister", 88, 305, .91, .24),
    (226, "open_latch", 9, 182, .88, .32),
    (280, "block/platemetal_bar3", 0, 213, 1.09, .29),
    (310, "shotgun_cock_close", 63, 212, .87, .45),
    (396, "weapon/foley/gun_whack2", 0, 231, .78, .44),
    (433, "close_click", 57, 157, .72, .51),
    (531, "block/lock_hang", 29, 146, .91, .14),
])

# Ticks 60/73. The new box seats at frame 346 and the lid rebounds at 351.
mix("box", 456, [
    (0, "insert_canister", 0, 409, .94, .42),
    (60, "insert_rocket", 212, 311, .81, .32),
    (145, "insert_large", 6, 294, .90, .53),
    (222, "impact1", 33, 232, .84, .49),
    (271, "block/platemetal_bar3", 0, 171, .73, .44),
    (373, "close_click", 60, 81, 1.08, .31),
])

# Small grip and weight shifts are shared across raise, lower and inspection.
mix("shift", 360, [
    (0, "turret/howard_reload", 524, 343, .81, .30),
    (17, "weapon/c_swing", 0, 334, 1.11, .15),
    (24, "mag_small_remove", 4, 303, .91, .45),
    (94, "weapon/foley/gun_whack", 12, 255, .89, .23),
    (172, "block/lock_hang", 18, 184, .72, .19),
])

# The player moves only the handle 0.08 model units during inspection.
# A short stop and spring return here must not sound like a loaded bolt.
mix("check", 420, [
    (0, "mag_small_insert", 8, 208, .92, .24),
    (35, "shotgun_cock_open", 41, 224, .85, .44),
    (130, "block/platemetal_bar3", 0, 166, 1.15, .26),
    (199, "lever_cock", 406, 214, .89, .34),
    (276, "weapon/gl_close", 109, 142, .92, .37),
    (308, "weapon/foley/gun_whack2", 0, 108, .97, .31),
])

# Ticks 104/117. Travel to the rear lasts about 400 ms. The two original
# bolt events at the end of travel and on return remain separate.
mix("handle", 453, [
    (0, "open_latch", 0, 148, .86, .28),
    (25, "turret/howard_reload", 687, 316, .92, .25),
    (45, "shotgun_cock_open", 0, 225, .88, .34),
    (96, "rifle_cock", 29, 307, .84, .49),
    (249, "insert_large", 19, 200, .83, .40),
    (345, "weapon/foley/gun_whack2", 6, 106, .84, .35),
])

# Tick 96/109, cover contacts the receiver at frame 408, with a small
# latch rebound about 100 ms later. Inspection uses the softer gain cue.
mix("cover", 355, [
    (0, "impact1", 57, 341, .83, .58),
    (6, "insert_large", 79, 252, .94, .53),
    (32, "block/platemetal_bar3", 0, 282, .70, .37),
    (96, "close_click", 58, 166, .79, .44),
    (149, "open_latch", 22, 201, 1.04, .20),
])

# Only the detent. A reversed aim can cancel the in-game lock event.
mix("sight", 155, [
    (0, "open_latch", 22, 123, .97, .38),
    (4, "block/platemetal_bar3", 0, 146, 1.18, .28),
    (31, "close_click", 58, 122, 1.02, .42),
])

# Preserve the 100 ms firing loop and the original cycle sound.
mix("cycle", 99, [
    (0, "bolt_open", 7, 56, 1.41, .56),
    (61, "bolt_close", 6, 38, 1.22, .65),
    (28, "weapon/casing/medium1", 7, 112, .87, .42 * .88),
    (34, "close_click", 59, 61, 1.17 / .87, .24 * .88),
    (47, "weapon/casing/small3", 0, 66, .88 * .87, .17 * .88),
])

