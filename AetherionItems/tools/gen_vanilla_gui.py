#!/usr/bin/env python3
"""The recipe-book button of the vanilla screens.

    python gen_vanilla_gui.py

The green recipe-book button becomes the Aetherion recipe book (menu icon item/gui/recipes.png) on a leather button
with a brass rim; clicking it opens our recipe book (AetherionItems RecipeBookListener). The screens themselves
(inventory, crafting table, furnace, chest ... and the recipe book's own panel and sprites) are drawn by
gen_book_screens.py since the UI pass (2026-12-12); this script used to recolour vanilla's greys to lavender stone.
Output: AetherionItems/resourcepack/assets/minecraft/textures/gui/sprites/recipe_book/button*.png.
"""
import os

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets'))
GUI = os.path.join(PACK, 'minecraft', 'textures', 'gui')
RECIPES_ICON = os.path.join(PACK, 'aetherion', 'textures', 'item', 'gui', 'recipes.png')

def hx(s):
    s = s.lstrip('#')
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))


# Recipe button, 20 x 18: our menu chrome (gen_gui_chrome.py) around the recipe book icon.
OUT = hx('#0b0806')
BEV_HI = hx('#4b3a28')
BEV_LO = hx('#120d09')
BODY = hx('#241a13')
ACCENT = hx('#d9a441')


def button(highlighted):
    im = Image.new('RGBA', (20, 18), (0, 0, 0, 0))
    px = im.load()
    rim = ACCENT if highlighted else OUT
    for y in range(18):
        for x in range(20):
            edge = x in (0, 19) or y in (0, 17)
            corner = (x in (0, 19)) and (y in (0, 17))
            if corner:
                continue
            if edge:
                px[x, y] = rim + (255,)
            elif x == 1 or y == 1:
                px[x, y] = BEV_HI + (255,)
            elif x == 18 or y == 16:
                px[x, y] = BEV_LO + (255,)
            else:
                px[x, y] = BODY + (255,)
    icon = Image.open(RECIPES_ICON).convert('RGBA')
    if icon.size != (16, 16):
        icon = icon.resize((16, 16), Image.NEAREST)
    if highlighted:
        lit = icon.copy()
        lp = lit.load()
        for y in range(16):
            for x in range(16):
                r, g, b, a = lp[x, y]
                if a:
                    lp[x, y] = (min(255, r + 28), min(255, g + 28), min(255, b + 28), a)
        icon = lit
    im.alpha_composite(icon.crop((1, 1, 15, 15)), (3, 2))
    return im


def save(im, *parts):
    path = os.path.join(GUI, *parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im.save(path)


def main():
    save(button(False), 'sprites', 'recipe_book', 'button.png')
    save(button(True), 'sprites', 'recipe_book', 'button_highlighted.png')
    print('recipe button: 2 sprites')


if __name__ == '__main__':
    main()
