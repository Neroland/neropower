"""Stellarator sounds: the running ring, the plasma lighting up and the plasma collapsing."""


def hum(k, rng):
    """A deep choir of three close tones that slowly turns, over a whisper of moving gas. 2 s loop."""
    dur = 2.0
    low = k.mix(k.gain(k.sine(58.0, dur), 0.5), k.gain(k.sine(58.5, dur), 0.45), k.gain(k.sine(87.0, dur), 0.3))
    high = k.gain(k.mix(k.sine(174.0, dur), k.sine(174.5, dur)), 0.1)
    gas = k.gain(k.tremolo(k.bandpass(k.noise(rng, dur), 300.0, 1500.0), 1.0, 0.5), 0.14)
    return k.loopable(k.mix(low, high, gas), 0.1)


def ignite(k, rng):
    """A rising sweep that opens into a soft chord. 2.6 s."""
    rise = k.env(k.mix(k.gain(k.sine((70.0, 440.0), 1.3), 0.6), k.gain(k.bandpass(k.noise(rng, 1.3), 400.0, 3800.0), 0.35)),
                 [(0.0, 0.0), (0.8, 0.9), (1.0, 0.4)])
    chord = k.env(k.mix(k.gain(k.sine(220.0, 1.5), 0.4), k.gain(k.sine(330.0, 1.5), 0.3), k.gain(k.sine(440.0, 1.5), 0.25)),
                  [(0.0, 0.0), (0.06, 1.0), (1.0, 0.0)])
    thump = k.decay(k.sine((120.0, 48.0), 0.5), 0.1)
    return k.mix(rise, k.at(chord, 1.1), k.at(k.gain(thump, 0.6), 1.15))


def collapse(k, rng):
    """The choir slides down and goes out, with a breath of cold gas after it. 2.4 s."""
    slide = k.env(k.mix(k.gain(k.sine((330.0, 42.0), 1.2), 0.7), k.gain(k.sine((247.0, 36.0), 1.2), 0.4)),
                  [(0.0, 0.9), (0.7, 0.6), (1.0, 0.0)])
    breath = k.env(k.bandpass(k.noise(rng, 1.5), 250.0, 2600.0), [(0.0, 0.0), (0.12, 0.7), (1.0, 0.0)])
    thump = k.decay(k.sine((90.0, 38.0), 0.6), 0.12)
    return k.mix(slide, k.at(k.gain(breath, 0.6), 0.85), k.at(k.gain(thump, 0.8), 0.9))


SOUNDS = [
    ("stellarator.hum", hum, {"subtitle": "Stellarator hums", "loop": True, "peak": 0.5}),
    ("stellarator.ignite", ignite, {"subtitle": "Stellarator lights up", "attenuation": 32}),
    ("stellarator.collapse", collapse, {"subtitle": "Plasma collapses", "attenuation": 32}),
]
