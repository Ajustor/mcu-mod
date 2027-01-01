"""The sounds of the heroes, made here from sines and noise: nothing is taken from a film.

Usage: python tools/gen_sounds.py [name...]   -> build/sounds/<name>[_n].ogg, mono, and build/sounds/all.mp3 to listen to them in order
`install` as first word: into the resources instead, with sounds.json.
"""
import json
import subprocess
import sys
from pathlib import Path

import numpy as np

RATE = 44100
ROOT = Path(__file__).resolve().parent.parent
LISTEN = ROOT / "build" / "sounds"
INSTALLED = ROOT / "src" / "main" / "resources" / "assets" / "mcu" / "sounds"


# ---------------------------------------------------------------------------------------------------------------- tools
def time(seconds):
    return np.arange(int(seconds * RATE)) / RATE


def tone(freq, seconds=None, shape="sine", phase=0.0):
    """`freq` is a number, or one for each sample."""
    if np.isscalar(freq):
        freq = np.full(len(time(seconds)), float(freq))
    p = 2 * np.pi * np.cumsum(freq) / RATE + phase
    if shape == "saw":                      # a few harmonics only: no aliasing
        return sum(np.sin(k * p) / k * (k * freq < RATE / 2.2) for k in range(1, 16)) * 0.6
    if shape == "square":
        return sum(np.sin(k * p) / k * (k * freq < RATE / 2.2) for k in range(1, 16, 2)) * 0.8
    return np.sin(p)


def glide(a, b, seconds, bend=1.0):
    """From one pitch to another, evenly to the ear."""
    x = np.linspace(0, 1, len(time(seconds))) ** bend
    return a * (b / a) ** x


def band(x, low=None, high=None, soft=0.25):
    """Only what lies between those two pitches."""
    f, spectrum = np.fft.rfftfreq(len(x), 1 / RATE), np.fft.rfft(x)
    gain = np.ones(len(f))
    octave = np.log2(np.maximum(f, 1))
    if low:
        gain *= 1 / (1 + np.exp(-(octave - np.log2(low)) / soft * 2))
    if high:
        gain *= 1 / (1 + np.exp((octave - np.log2(high)) / soft * 2))
    return np.fft.irfft(spectrum * gain, len(x))


def noise(rng, seconds, low=None, high=None):
    n = band(rng.standard_normal(len(time(seconds))), low, high)
    return n / (np.abs(n).max() + 1e-9)


def swept(rng, seconds, a, b, wide=0.8, bend=1.0):
    """Wind whose pitch moves: noise cut in slices that overlap."""
    n, size = len(time(seconds)), 2048
    raw, out = rng.standard_normal(n + size), np.zeros(n + size)
    window, f = np.hanning(size), np.maximum(np.fft.rfftfreq(size, 1 / RATE), 1)
    for start in range(0, n, size // 4):
        middle = a * (b / a) ** ((start / n) ** bend)
        gain = np.exp(-0.5 * (np.log2(f / middle) / wide * 2) ** 2)
        out[start:start + size] += np.fft.irfft(np.fft.rfft(raw[start:start + size] * window) * gain, size) * window
    out = out[:n]
    return out / (np.abs(out).max() + 1e-9)


def env(n, attack, release, curve=4.0):
    """Up in `attack` seconds, then dying away in about `release`."""
    t = np.arange(n) / RATE
    return np.minimum(t / max(attack, 1e-4), 1) * np.exp(-np.maximum(t - attack, 0) * curve / release)


def points(seconds, *at):
    """A broken line: (time, value) pairs."""
    return np.interp(time(seconds), [a for a, _ in at], [b for _, b in at])


def mix(seconds, *layers):
    """(start, gain, samples) one over the other."""
    out = np.zeros(len(time(seconds)))
    for start, gain, x in layers:
        i = int(start * RATE)
        x = x[:max(0, len(out) - i)]
        out[i:i + len(x)] += gain * x
    return out


def bell(partials, seconds, strike=0.001):
    """(pitch, gain, how long it rings)"""
    t = time(seconds)
    return sum(g * np.sin(2 * np.pi * f * t + i) * np.exp(-t * 4 / d) for i, (f, g, d) in enumerate(partials)) * np.minimum(t / strike, 1)


def room(x, rng, size=0.6, wet=0.25, dark=4000):
    """The walls around."""
    tail = rng.standard_normal(int(size * RATE)) * np.exp(-np.arange(int(size * RATE)) / RATE * 6 / size)
    tail = band(tail, 150, dark)
    n = len(x) + len(tail)
    back = np.fft.irfft(np.fft.rfft(x, n) * np.fft.rfft(tail, n), n)
    return np.concatenate([x, np.zeros(len(tail))]) + back / (np.abs(back).max() + 1e-9) * wet * np.abs(x).max()


def drive(x, amount):
    return np.tanh(x * amount) / np.tanh(amount)


# ---------------------------------------------------------------------------------------------------------------- Iron Man
def repulsor(rng, v):
    k = (1, 1.07, 0.94)[v]
    charge = tone(glide(700 * k, 2600 * k, 0.13, 1.6)) * points(0.13, (0, 0), (0.13, 1))
    n = 0.42
    shot = tone(glide(1900 * k, 190 * k, n, 0.45), shape="saw") * env(len(time(n)), 0.002, 0.24)
    hiss = swept(rng, n, 6000, 700, 1.4, 0.6) * env(len(time(n)), 0.002, 0.22)
    thump = tone(glide(170, 48, 0.3, 0.5)) * env(len(time(0.3)), 0.002, 0.24)
    return room(drive(mix(0.62, (0, 0.28, charge), (0.12, 0.45, shot), (0.12, 0.6, hiss), (0.12, 0.9, thump)), 1.6), rng, 0.4, 0.2)


def unibeam(rng, v):
    n = 1.7
    swell = points(n, (0, 0), (0.45, 0.55), (0.5, 1), (1.25, 0.9), (n, 0))
    wobble = 1 + 0.012 * tone(31, n)
    core = sum(tone(np.full(len(time(n)), f) * wobble * points(n, (0, 0.6), (0.48, 1.0), (n, 0.96)), shape="saw", phase=i) for i, f in enumerate((92, 92.9, 138.3, 184.7))) / 3
    high = tone(glide(900, 3100, 0.5, 1.4)) * points(0.5, (0, 0), (0.48, 1), (0.5, 0))
    air = swept(rng, n, 900, 3800, 1.5, 0.4) * swell
    boom = tone(glide(130, 36, 0.7, 0.5)) * env(len(time(0.7)), 0.004, 0.6)
    return room(drive(mix(n, (0, 0.6, core * swell), (0, 0.2, high), (0, 0.4, air), (0.47, 1.0, boom)), 1.8), rng, 0.8, 0.25)


def helmet(rng, v):
    motor = tone(glide(210, 640, 0.2), shape="square") * points(0.2, (0, 0), (0.03, 1), (0.17, 0.9), (0.2, 0))
    slide = swept(rng, 0.22, 1800, 4200, 1.0) * points(0.22, (0, 0), (0.05, 1), (0.22, 0.3))
    clank = bell([(1230, 1, 0.12), (1874, .7, 0.10), (2951, .5, 0.07), (4410, .4, 0.05), (640, .8, 0.10)], 0.3)
    tick = noise(rng, 0.02, 2500) * env(len(time(0.02)), 0.0005, 0.012)
    seal = swept(rng, 0.25, 5200, 2600, 1.2) * env(len(time(0.25)), 0.01, 0.2)
    on = (tone(1318, 0.09) + 0.5 * tone(2637, 0.09)) * env(len(time(0.09)), 0.006, 0.08)
    return room(mix(0.75, (0, 0.14, band(motor, 200, 3000)), (0, 0.25, slide), (0.2, 0.7, clank), (0.2, 0.8, tick), (0.225, 0.22, seal), (0.3, 0.5, clank * 0.5), (0.45, 0.16, on), (0.54, 0.16, np.roll(on, 0) * 1.0)), rng, 0.3, 0.18)


def thrusters(rng, v):
    """Goes round: every wave has a whole number of turns, and the noise is its own neighbour."""
    n = 2.0
    size = len(time(n))
    f = np.fft.rfftfreq(size, 1 / RATE)

    def ring(low, high):
        gain = 1 / (1 + (low / np.maximum(f, 1)) ** 4) / (1 + (f / high) ** 4)
        x = np.fft.irfft(gain * np.exp(2j * np.pi * rng.random(len(f))), size)
        return x / np.abs(x).max()
    flutter = 1 + 0.18 * tone(17, n) + 0.12 * tone(23.5, n)
    whine = tone(620, n) * 0.5 + tone(1243, n) * 0.25 + tone(311, n) * 0.5
    return drive(0.75 * ring(70, 420) * flutter + 0.35 * ring(900, 3800) * (1 + 0.1 * tone(11, n)) + 0.09 * whine, 1.3)


# ---------------------------------------------------------------------------------------------------------------- Captain America
METAL = ((1, 1, 1.0), (1.506, .62, .8), (2.092, .55, .62), (2.71, .36, .5), (3.61, .3, .34), (4.98, .2, .22), (6.4, .14, .14))


def struck(base, long, seconds):
    """A disc of vibranium: many notes that do not agree, two by two almost the same."""
    return bell([(base * r * d, g, long * l) for r, g, l in METAL for d in (1, 1.004)], seconds)


def shield_throw(rng, v):
    k = (1, 1.06)[v]
    n = 0.55
    whoosh = swept(rng, n, 500 * k, 2300 * k, 1.0, 0.7) * points(n, (0, 0), (0.12, 1), (n, 0))
    spin = 0.55 + 0.45 * tone(glide(16, 26, n))
    return room(mix(n, (0, 0.9, whoosh * spin), (0, 0.16, struck(1040 * k, 0.5, n) * points(n, (0, 0.6), (0.1, 1), (n, 0)) * spin)), rng, 0.25, 0.12)


def shield_bounce(rng, v):
    k = (1, 0.91, 1.1)[v]
    hit = noise(rng, 0.03, 1500, 9000) * env(len(time(0.03)), 0.0005, 0.015)
    thud = tone(glide(240 * k, 110, 0.1, 0.5)) * env(len(time(0.1)), 0.001, 0.08)
    return room(mix(1.0, (0, 0.5, struck(880 * k, 0.75, 1.0)), (0, 0.8, hit), (0, 0.6, thud)), rng, 0.4, 0.16)


def perfect_parry(rng, v):
    deep = tone(glide(160, 62, 0.4, 0.5)) * env(len(time(0.4)), 0.001, 0.35)
    hit = noise(rng, 0.05, 1200, 9000) * env(len(time(0.05)), 0.0005, 0.02)
    shimmer = tone(np.full(len(time(1.4)), 2640.0) * (1 + 0.003 * tone(6.5, 1.4))) * env(len(time(1.4)), 0.05, 1.1)
    return room(drive(mix(1.5, (0, 0.45, struck(660, 1.5, 1.5)), (0, 0.3, struck(990, 1.1, 1.5)), (0, 0.9, hit), (0, 1.0, deep), (0.02, 0.12, shimmer)), 1.3), rng, 0.9, 0.3, 6000)


# ---------------------------------------------------------------------------------------------------------------- Thor
def crackle(rng, seconds, rate, low=900):
    """Sparks: short clicks at random."""
    n, out = len(time(seconds)), np.zeros(len(time(seconds)))
    for at in rng.integers(0, n, int(rate * seconds)):
        size = min(n - at, rng.integers(60, 700))
        out[at:at + size] += rng.standard_normal(size) * np.exp(-np.arange(size) * 6 / size) * rng.uniform(0.2, 1)
    return band(out, low, 11000)


def hammer_throw(rng, v):
    k = (1, 0.92)[v]
    n = 0.7
    whoosh = swept(rng, n, 220 * k, 900 * k, 1.1, 0.7) * points(n, (0, 0), (0.12, 1), (n, 0))
    beat = 0.5 + 0.5 * np.maximum(0, tone(glide(9, 17, n)))
    low = tone(glide(75 * k, 120 * k, n)) * points(n, (0, 0), (0.12, 1), (n, 0))
    return room(mix(n, (0, 1.0, whoosh * beat), (0, 0.5, low * beat), (0, 0.10, crackle(rng, n, 30) * points(n, (0, 1), (n, 0)))), rng, 0.35, 0.16, 2500)


def hammer_catch(rng, v):
    slap = noise(rng, 0.06, 300, 3500) * env(len(time(0.06)), 0.0008, 0.04)
    body = tone(glide(190, 68, 0.25, 0.5)) * env(len(time(0.25)), 0.001, 0.2)
    ringing = bell([(412, 1, .5), (655, .7, .42), (1010, .5, .3), (1587, .35, .2), (2390, .2, .12)], 0.7)
    return room(drive(mix(0.8, (0, 0.8, slap), (0, 1.0, body), (0, 0.35, ringing), (0.02, 0.16, crackle(rng, 0.3, 90) * env(len(time(0.3)), 0.01, 0.25))), 1.4), rng, 0.4, 0.2)


def hammer_spin(rng, v):
    """Goes round: one whistle a turn at full speed, see SpinMotion.FASTEST. Eight turns, none like the next, cut where it is quietest."""
    turns, each = 8, round(360 / 97 / 20 * RATE)
    n = (turns * each + 0.5) / RATE             # `noise` has no seam either: it is made from a spectrum
    close = 0.5 - 0.5 * np.cos(2 * np.pi * np.arange(turns * each) / each)
    near = close ** 3 * np.repeat(rng.uniform(0.8, 1.0, turns), each)
    return 0.7 * noise(rng, n, 90, 260) * (0.35 + 0.65 * close) + 1.0 * noise(rng, n, 420, 900) * (0.1 + near) + 0.45 * noise(rng, n, 1500, 4200) * (0.04 + near)


def hammer_hurl(rng, v):
    """What spinning it adds to a throw: the wind it has gathered, let go at once."""
    wind = swept(rng, 0.9, 2600, 180, 1.0, 0.6) * points(0.9, (0, 0), (0.03, 1), (0.25, 0.7), (0.9, 0))
    thump = tone(glide(130, 38, 0.5, 0.5)) * env(len(time(0.5)), 0.003, 0.45)
    metal = bell([(412, 1, .5), (883, .6, .35), (1377, .35, .25)], 0.7)
    return room(mix(1.0, (0, 0.9, wind), (0, 1.0, thump), (0.01, 0.12, metal), (0.02, 0.2, crackle(rng, 0.5, 60))), rng, 0.4, 0.16, 2500)


def lightning(rng, v):
    n = 1.9
    crack = noise(rng, 0.16, 700, 12000) * env(len(time(0.16)), 0.0006, 0.09)
    tear = crackle(rng, 0.5, 260, 1200) * env(len(time(0.5)), 0.002, 0.35)
    roll = band(rng.standard_normal(len(time(n))), 28, 230) * points(n, (0, 0), (0.03, 1), (0.25, 0.6), (0.42, 0.85), (0.8, 0.4), (n, 0))
    roll /= np.abs(roll).max()
    buzz = tone(np.full(len(time(0.35)), 118.0), shape="saw") * env(len(time(0.35)), 0.002, 0.25) * (0.6 + 0.4 * rng.random(len(time(0.35))))
    return room(drive(mix(n, (0, 1.0, crack), (0.05 * (v + 1), 0.7, crack[::1]), (0, 0.6, tear), (0, 1.0, roll), (0, 0.25, buzz)), 1.7), rng, 0.9, 0.25, 2500)


# ---------------------------------------------------------------------------------------------------------------- the mystic arts
def portal(rng, v):
    n = 1.5
    turn = 0.45 + 0.55 * np.maximum(0, tone(points(n, (0, 3), (0.8, 13), (n, 11))))
    sparks = crackle(rng, n, 420, 2600) * turn * points(n, (0, 0), (0.25, 0.9), (1.0, 1), (n, 0.15))
    fire = swept(rng, n, 700, 2400, 1.3, 0.8) * points(n, (0, 0), (0.7, 1), (n, 0.2)) * turn
    hum = sum(tone(f, n, phase=i) for i, f in enumerate((110, 164.8, 220.6))) / 3 * points(n, (0, 0), (0.9, 1), (n, 0))
    return room(mix(n, (0, 0.55, sparks), (0, 0.6, fire), (0, 0.4, hum)), rng, 0.5, 0.2, 7000)


def mandala(rng, v):
    k = (1, 1.122)[v]
    n = 0.9
    notes = [(0.0, 392), (0.05, 587.3), (0.10, 784), (0.15, 1174.7)]
    layers = [(at, 0.22, bell([(f * k, 1, .7), (f * k * 2.76, .3, .3), (f * k * 1.003, .7, .7)], n - at, 0.004)) for at, f in notes]
    fizz = swept(rng, 0.45, 2500, 7000, 1.0) * env(len(time(0.45)), 0.03, 0.35)
    return room(mix(n, *layers, (0, 0.28, fizz), (0, 0.3, tone(glide(98 * k, 196 * k, 0.3)) * env(len(time(0.3)), 0.05, 0.25))), rng, 0.7, 0.28, 7000)


# ---------------------------------------------------------------------------------------------------------------- Spider-Man, the Hulk
def web_shot(rng, v):
    k = (1, 1.1, 0.92)[v]
    pop = tone(glide(900 * k, 260 * k, 0.05, 0.6)) * env(len(time(0.05)), 0.001, 0.04)
    jet = swept(rng, 0.26, 5200 * k, 2100 * k, 0.9, 0.7) * env(len(time(0.26)), 0.004, 0.2)
    line = tone(glide(1500 * k, 2900 * k, 0.2, 0.8)) * env(len(time(0.2)), 0.02, 0.15) * (0.6 + 0.4 * tone(70, 0.2))
    return room(mix(0.32, (0, 0.7, pop), (0.006, 0.8, jet), (0.02, 0.10, line)), rng, 0.2, 0.1)


def spider_sense(rng, v):
    n = 1.1
    shiver = 0.5 + 0.5 * tone(points(n, (0, 26), (0.4, 17), (n, 11)))
    high = sum(tone(np.full(len(time(n)), f) * (1 + 0.006 * tone(5 + i, n)), phase=i) for i, f in enumerate((1864, 1975, 2489, 2637))) / 4
    under = tone(glide(150, 92, n)) * points(n, (0, 0), (0.05, 1), (n, 0))
    return room(mix(n, (0, 0.6, high * shiver * points(n, (0, 0), (0.04, 1), (0.4, 0.6), (n, 0))), (0, 0.5, under * shiver)), rng, 0.8, 0.3, 8000)


def hulk_roar(rng, v):
    n = 1.9
    k = (1, 0.9)[v]
    pitch = points(n, (0, 74), (0.18, 122), (0.7, 112), (1.3, 88), (n, 58)) * k
    rough = np.cumsum(rng.standard_normal(len(time(n))))
    rough = band(rough - np.linspace(rough[0], rough[-1], len(rough)), 12, 70)
    pitch = pitch * (1 + 0.10 * rough / np.abs(rough).max())
    throat = tone(pitch, shape="saw") + 0.7 * tone(pitch * 0.5, shape="saw") + 0.4 * tone(pitch * 1.013, shape="saw")
    throat *= 0.65 + 0.35 * tone(points(n, (0, 34), (0.6, 27), (n, 19)))
    breath = noise(rng, n, 250, 4500) * 0.55
    raw, mouth = throat + breath, 0                                       # a big chest: low vowels, from "oh" to "ah"
    for low, wide, gain in ((330, .55, 1.0), (640, .5, 1.0), (1080, .45, .6), (2350, .5, .28)):
        mouth = mouth + gain * band(raw, low * k * 2 ** -wide, low * k * 2 ** wide, 0.35)
    chest = tone(pitch * 0.5) * 0.6
    shape = points(n, (0, 0), (0.09, 0.8), (0.25, 1), (0.95, 0.95), (1.5, 0.45), (n, 0))
    return room(drive((mouth / np.abs(mouth).max() + chest * 0.5) * shape, 3.2), rng, 0.9, 0.22, 2600)


# ---------------------------------------------------------------------------------------------------------------- the monolith
def aether_whisper(rng, v):
    """Breath shaped by a mouth that says nothing one knows: syllables of noise, some of them from far behind."""
    n, whole = 2.6, 0
    for far, count in ((1.0, 6), (0.45, 8)):
        voice, at = np.zeros(len(time(n))), 0.1 + rng.random() * 0.2
        for _ in range(count):
            long = rng.uniform(0.12, 0.34)
            if at + long > n - 0.5:
                break
            first, second = rng.uniform(380, 900), rng.uniform(1200, 2600)
            breath = noise(rng, long, 250, 7000)
            said = band(breath, first / 1.3, first * 1.3) * 1.2 + band(breath, second / 1.2, second * 1.2) + band(breath, 4200, 7000) * rng.choice((0.1, 0.7))
            said = said * np.sin(np.linspace(0, np.pi, len(said))) ** 0.7
            start = int(at * RATE)
            voice[start:start + len(said)] += said[:len(voice) - start]
            at += long + rng.uniform(0.02, 0.12)
        whole = whole + voice * far
    low = tone(points(n, (0, 58), (1.2, 52), (n, 47))) * points(n, (0, 0), (0.7, 0.10), (1.8, 0.10), (n, 0))
    return room(whole / np.abs(whole).max() + low, rng, 1.4, 0.45, 5000)


def aether_pulse(rng, v):
    """Two beats, felt more than heard, then stone that settles."""
    def beat(pitch, long):
        return tone(glide(pitch * 1.7, pitch, long, 0.4)) * env(len(time(long)), 0.012, long * 0.55)
    grit = band(crackle(rng, 0.8, 26, 200), 200, 1400) * points(0.8, (0, 0.6), (0.8, 0))
    return room(drive(mix(1.5, (0, 1.0, beat(46, 0.4)), (0.3, 0.75, beat(41, 0.45)), (0.05, 0.10, grit)), 1.5), rng, 0.6, 0.15, 900)


def siren(rng, v):
    """Turned by hand, one push of the crank: it climbs, holds, and sinks. Two horns, one a little lower."""
    n = 3.0
    climb = points(n, (0, 210), (1.1, 520), (1.7, 540), (n, 230))
    loud = points(n, (0, 0.25), (0.8, 1), (1.9, 1), (n, 0.25))
    horn = tone(climb, shape="saw") + 0.7 * tone(climb * 0.84, shape="saw") + 0.25 * tone(climb * 2.01, shape="square")
    teeth = 1 + 0.18 * tone(climb / 9)
    breath = noise(rng, n, 500, 2600)[:len(horn)] * 0.10
    return room(band(drive(horn * teeth * loud * 0.5, 1.8), 180, 3400) + breath * loud, rng, 1.1, 0.35, 3000)


# ---------------------------------------------------------------------------------------------------------------- the dark world
def svartalf_wind(rng, v):
    """Low and never still, over a flat land: three gusts that overlap, and a thin whistle on the edges of the wrecks. Its end is its beginning."""
    n = 16.0
    turn, whole = time(n) / n * 2 * np.pi, noise(rng, n, 40, 190) * 0.5
    for low, high, count, share in ((70, 260, 2, 0.9), (150, 480, 3, 0.45), (620, 900, 5, 0.05)):
        gust = 0.5 + 0.5 * np.sin(count * turn + rng.uniform(0, 6.28) + 0.8 * np.sin(turn + rng.uniform(0, 6.28)))
        whole = whole + noise(rng, n, low, high) * gust ** 2 * share
    return whole


def dark_ship(rng, v):
    """Something long and heavy that nothing carries: a chord too low to be one, beating against itself, and the air it pushes aside."""
    n = 5.5
    shape = points(n, (0, 0), (1.6, 0.8), (3.0, 1), (4.2, 0.55), (n, 0))
    fall = points(n, (0, 1.06), (3.0, 1.0), (n, 0.90))
    drone = sum(tone(low * fall, shape="saw") * share for low, share in ((41, 1.0), (41.7, 0.9), (61.6, 0.5), (92.8, 0.22)))
    throb = 0.72 + 0.28 * tone(points(n, (0, 2.2), (3, 3.4), (n, 2.0)))
    air = swept(rng, n, 180, 520, 1.0, 0.8)[:len(drone)] * 0.35
    return room(drive(band(drone, 30, 900) * throb * shape * 0.6, 2.2) + air * shape ** 2, rng, 1.8, 0.35, 1400)


def dark_matter(rng, v):
    """Everything around is sucked in, stops, and opens: a breath that runs backwards for a second, then a hollow that hums."""
    before, after = 1.0, 1.6
    breath = swept(rng, before, 2400, 160, 0.7, 1.4) * points(before, (0, 0.05), (0.85, 1), (before, 0.1))
    rise = tone(glide(150, 48, before, 1.5)) * points(before, (0, 0), (0.9, 0.7), (before, 0.2))
    hollow = tone(glide(64, 38, after, 0.5)) * points(after, (0, 1), (0.3, 0.8), (after, 0)) + 0.35 * tone(97, after) * tone(5.5, after) * points(after, (0, 0.6), (after, 0))
    return room(drive(mix(before + after + 0.2, (0, 0.7, breath), (0, 0.8, rise), (before, 1.1, hollow)), 1.6), rng, 1.1, 0.3, 1800)


# ---------------------------------------------------------------------------------------------------------------- Korath
def korath_ship(rng, v):
    """It comes down out of sight: two engines that beat against each other, lower and nearer, then the ground, then steam."""
    n = 6.0
    near = points(n, (0, 0.05), (1.6, 0.35), (3.6, 1), (4.3, 1), (4.7, 0.25), (n, 0))
    fall = points(n, (0, 1.5), (3.8, 1), (4.4, 0.92), (n, 0.45))
    engines = sum(tone(f * fall, shape="saw", phase=i) for i, f in enumerate((58, 61.5, 87, 116.8))) / 4
    whine = (tone(740 * fall) + 0.5 * tone(1118 * fall)) * (1 + 0.3 * tone(13, n)) * 0.12
    wash = noise(rng, n, 60, 700) * 0.8 + swept(rng, n, 2600, 500, 1.2) * 0.35
    thud = tone(glide(92, 30, 0.6, 0.5)) * env(len(time(0.6)), 0.004, 0.5) + noise(rng, 0.6, 60, 900) * env(len(time(0.6)), 0.002, 0.3) * 0.6
    steam = swept(rng, 1.2, 5200, 2400, 1.3) * env(len(time(1.2)), 0.05, 1.0)
    return room(band(drive(mix(n, (0, 0.9, engines * near), (0, 1, whine * near), (0, 0.8, wash * near), (4.35, 1.1, thud), (4.6, 0.22, steam)), 1.5), 28, 5200), rng, 1.3, 0.3, 1800)


def korath_shot(rng, v):
    """A lump of light thrown out of a long barrel: a dry crack, a low blow, and the spring of the coils."""
    k, n = (1, 1.06, 0.95)[v], 0.4
    crack = noise(rng, 0.05, 1500, 9000) * env(len(time(0.05)), 0.0008, 0.035)
    body = tone(glide(620 * k, 85 * k, n, 0.35), shape="square") * env(len(time(n)), 0.001, 0.2)
    coil = tone(glide(2300 * k, 900 * k, 0.28, 0.6)) * tone(97 * k, 0.28) * env(len(time(0.28)), 0.002, 0.2)
    low = tone(glide(150, 44, 0.3, 0.5)) * env(len(time(0.3)), 0.002, 0.24)
    return room(drive(mix(0.55, (0, 0.6, crack), (0.004, 0.45, body), (0.01, 0.3, coil), (0, 0.9, low)), 1.8), rng, 0.45, 0.22)


def korath_charge(rng, v):
    """What the barrel does while it lights up: a hum that climbs in small steps, quicker and quicker."""
    n = 1.1
    climb = glide(180, 860, n, 1.5)
    beats = 0.6 + 0.4 * tone(glide(9, 34, n, 1.2))
    up = points(n, (0, 0), (0.25, 0.4), (1.0, 1), (n, 0))
    hum = tone(climb, shape="saw") * 0.4 + tone(climb * 1.5) * 0.3 + tone(climb * 3.02) * 0.12
    return room(mix(n, (0, 0.6, band(hum * beats * up, 120, 4200)), (0, 0.18, swept(rng, n, 900, 5200, 1.0) * up)), rng, 0.3, 0.15)


def mixtape(rng, v):
    """An old song nobody knows the name of: bass, drums, a guitar that scratches, an organ. Twelve bars at a hundred beats a minute, and round again."""
    beat, bars = 0.6, 12
    total = bars * 4 * beat
    note = lambda n: 440 * 2 ** ((n - 69) / 12)
    chords = [(45, (57, 60, 64, 67)), (45, (57, 60, 64, 67)), (50, (57, 60, 62, 66)), (50, (57, 60, 62, 66)), (45, (57, 60, 64, 67)), (45, (57, 60, 64, 67)),
              (41, (57, 60, 64, 65)), (43, (55, 59, 62, 65)), (48, (55, 59, 60, 64)), (47, (57, 59, 62, 65)), (52, (56, 59, 62, 64)), (52, (56, 59, 62, 68))]
    layers = []

    def put(at, gain, x):
        layers.append((at * beat, gain, x))
    kick = tone(glide(130, 45, 0.22, 0.4)) * env(len(time(0.22)), 0.002, 0.18)
    snare = noise(rng, 0.2, 900, 8000) * env(len(time(0.2)), 0.001, 0.13) + 0.5 * tone(190, 0.2) * env(len(time(0.2)), 0.001, 0.08)
    hat = noise(rng, 0.06, 6000, 11000) * env(len(time(0.06)), 0.0005, 0.035)
    clap = noise(rng, 0.16, 1100, 5000) * env(len(time(0.16)), 0.004, 0.1)
    for bar, (root, chord) in enumerate(chords):
        b = bar * 4
        for k in (0, 1.75, 2.5):
            put(b + k, 0.95, kick)
        for k in (1, 3):
            put(b + k, 0.5, snare)
            put(b + k, 0.3, clap)
        for k in range(8):
            put(b + k / 2 + (0.06 if k % 2 else 0), 0.2 if k % 2 else 0.13, hat)
        for k, step, long in ((0, 0, 0.7), (0.75, 0, 0.2), (1.5, 12, 0.3), (2, 7, 0.4), (2.75, 10, 0.25), (3.25, 12, 0.25), (3.5, 7, 0.4)):
            x = band(tone(note(root - 12 + step), long * beat + 0.06, "saw"), 40, 620)
            put(b + k, 0.75, x * env(len(x), 0.006, long * beat * 2.4))
        for k in (0.5, 1.25, 2.5, 3.25):                # the guitar, damped
            x = sum(tone(note(n + 12), 0.16, "square") for n in chord[1:]) / 3
            put(b + k, 0.2, band(x, 500, 4200) * env(len(x), 0.002, 0.1))
        pad = sum(tone(note(n) * (1 + 0.004 * np.sin(2 * np.pi * 5.5 * time(4 * beat)))) for n in chord) / 4
        put(b, 0.17, pad * points(4 * beat, (0, 0), (0.08, 1), (2.1, 0.8), (2.4, 0)))
    tune = [(0, 76, 1), (1, 74, .5), (1.5, 72, 1), (2.5, 69, 1.5), (5, 72, .5), (5.5, 74, .5), (6, 76, 1.5), (8, 78, 1), (9, 76, .5), (9.5, 74, 1), (10.5, 72, 1.5), (13, 69, .5), (13.5, 72, .5), (14, 74, 1.5),
            (16, 76, 1), (17, 79, .5), (17.5, 76, 1), (18.5, 74, 1.5), (21, 72, .5), (21.5, 74, .5), (22, 76, 1.5), (24, 77, 1.5), (25.5, 76, .5), (26, 72, 1.5), (28, 74, 1.5), (29.5, 71, .5), (30, 67, 1.5),
            (32, 72, 1), (33, 76, 1), (34, 79, 1.5), (36, 77, 1), (37, 74, 1), (38, 71, 1.5), (40, 76, 1), (41, 80, 1), (42, 83, 2), (44, 80, 1), (45, 76, 1), (46, 74, .5), (46.5, 71, 1)]
    for at, n, long in tune:
        s = long * beat + 0.1
        x = tone(note(n) * (1 + 0.006 * np.sin(2 * np.pi * 6 * time(s)) * np.minimum(time(s) / 0.25, 1)), shape="square")
        put(at, 0.3, band(x, 300, 3800) * points(s, (0, 0), (0.02, 1), (s - 0.1, 0.75), (s, 0)))
    x = band(mix(total, *layers), 60, 8500)
    return drive(x / np.abs(x).max(), 1.7)               # a small loudspeaker, a worn tape


#   name: (maker, variants, loudness, what it is)
SOUNDS = {
    "repulsor": (repulsor, 3, -17), "unibeam": (unibeam, 1, -15), "helmet": (helmet, 1, -20), "thrusters": (thrusters, 1, -22),
    "shield_throw": (shield_throw, 2, -20), "shield_bounce": (shield_bounce, 3, -18), "perfect_parry": (perfect_parry, 1, -16),
    "hammer_throw": (hammer_throw, 2, -18), "hammer_catch": (hammer_catch, 1, -17), "lightning": (lightning, 2, -14),
    "portal": (portal, 1, -20), "mandala": (mandala, 2, -20),
    "web_shot": (web_shot, 3, -19), "spider_sense": (spider_sense, 1, -21), "hulk_roar": (hulk_roar, 2, -14),
    # Always at the end: the place of a sound is what its noise is drawn from.
    "hammer_spin": (hammer_spin, 1, -21), "hammer_hurl": (hammer_hurl, 1, -15),
    "aether_whisper": (aether_whisper, 3, -24), "aether_pulse": (aether_pulse, 1, -20),
    "siren": (siren, 1, -18),
    "svartalf_wind": (svartalf_wind, 1, -30),
    "dark_ship": (dark_ship, 1, -17), "dark_matter": (dark_matter, 1, -18),
    "korath_ship": (korath_ship, 1, -16), "korath_shot": (korath_shot, 3, -18), "korath_charge": (korath_charge, 1, -22),
    "mixtape": (mixtape, 1, -21),
}
LOOPS = {"mixtape", "thrusters", "hammer_spin", "svartalf_wind"}


def level(x, loud, loop):
    """The same loudness for all of one kind, no click at either end."""
    x = x - x.mean()
    parts = np.array([np.sqrt(np.mean(p ** 2)) for p in np.array_split(x, max(1, len(x) // 2205))])
    x = x * 10 ** (loud / 20) / np.sqrt(np.mean(parts[parts > parts.max() * 0.25] ** 2))
    top = np.abs(x).max()
    if top > 0.89:
        x = 0.89 * drive(x / top, 1.4) if top > 1.3 else x * 0.89 / top
    if not loop:
        x[:44] *= np.linspace(0, 1, 44)
        x[-2205:] *= np.linspace(1, 0, 2205)
    return x


def save(path, x, *options):
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", *options, str(path)], input=x.astype("<f4").tobytes(), check=True)


def main():
    asked = sys.argv[1:]
    out = LISTEN
    if asked[:1] == ["install"]:
        out, asked = INSTALLED, asked[1:]
    out.mkdir(parents=True, exist_ok=True)
    tape = []
    for index, (name, (make, variants, loud)) in enumerate(SOUNDS.items()):
        if asked and name not in asked:
            continue
        for v in range(variants):
            x = level(make(np.random.default_rng(1000 * index + v), v), loud, name in LOOPS)
            save(out / f"{name}{f'_{v + 1}' if variants > 1 else ''}.ogg", x, "-c:a", "libvorbis", "-q:a", "4", "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact")
            tape += [x, np.zeros(int(0.35 * RATE))]
            print(f"{name} {v + 1}/{variants}: {len(x) / RATE:.2f} s, peak {np.abs(x).max():.2f}")
        tape.append(np.zeros(int(0.8 * RATE)))
    if out == INSTALLED:
        table = {name: {"subtitle": f"subtitles.mcu.{name}", "sounds": [f"mcu:{name}{f'_{v + 1}' if variants > 1 else ''}" for v in range(variants)]}
                 for name, (_, variants, _) in SOUNDS.items()}
        (INSTALLED.parent / "sounds.json").write_text(json.dumps(table, indent=2) + "\n", encoding="utf-8")
    if out == LISTEN and not asked:
        save(out / "all.mp3", np.concatenate(tape), "-b:a", "160k")


if __name__ == "__main__":
    main()
