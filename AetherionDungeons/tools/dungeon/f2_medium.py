"""Floor 2, Frostbound: the medium rooms (see floor2.py for the floor's story, look and the room list PLAN).

Each room: `@room def f2_<id>()` returning a finished core.Room (f2_kit.new(...), ..., r.finish()).
"""
import math

import numpy as np

import core
import kit
import f2_kit as fk
from f2_kit import F2
from kit import stair, slab

ROOMS = {}


def room(fn):
    ROOMS[fn.__name__] = fn
    return fn
