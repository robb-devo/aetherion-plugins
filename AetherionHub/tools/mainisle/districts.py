"""The districts of the main island, in the order they are built (see docs/mainisland/DESIGN.md).

Each district module has plan(g) (claims and levels its ground before the terrain is laid) and build(w, g)
(sets its blocks, props and marks into the world).
"""
import bridges
import capital
import farm
import harbour
import leaps
import mine
import shore
import timber

MODULES = [("capital", capital), ("harbour", harbour), ("shore", shore), ("mine", mine), ("leaps", leaps), ("farm", farm),
           ("timber", timber), ("bridges", bridges)]


def plan(g, only=None):
    for name, m in MODULES:
        if only is None or name in only:
            m.plan(g)


def build(w, g, only=None, log=print):
    for name, m in MODULES:
        if only is None or name in only:
            m.build(w, g, log)
