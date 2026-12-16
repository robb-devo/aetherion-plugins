"""Floor 1, the Warden's Prison: the medium rooms. The floor's story and look: floor1.py."""
import math

import numpy as np

import core
import kit
from kit import F1, stair, slab

ROOMS = {}


def room(fn):
    ROOMS[fn.__name__] = fn
    return fn
