# The new Foraging Isle's places

Written by `AetherionForaging/tools/isle/places.py` from the built isle; the files beside this one hold
the same numbers in each plugin's own format. A y is where feet stand unless the line says block.

## landmark

| id | at | | |
|---|---|---|---|
| landing | 559.5 90 -207.5 | box 550 85 -217 .. 582 103 -188 | The Landing (elderwood) |
| sawyers_clearing | 650.5 96 -272.5 | box 637 91 -286 .. 663 111 -260 | The Sawyers' Clearing (elderwood) |
| woodwrights_yard | 665.5 97 -317.5 | box 653 92 -330 .. 677 112 -306 | The Woodwright's Yard (elderwood) |
| wayshrine | 621.5 90 -143.5 | box 611 85 -154 .. 631 105 -134 | The Wayshrine (elderwood) |
| rangers_gate | 701.5 106 -329.5 | box 699 102 -337 .. 710 117 -323 | The Ranger's Gate |
| frostpine_lodge | 785.5 116 -319.5 | box 772 111 -333 .. 798 131 -307 | The Frostpine Lodge (frostpine) |
| frost_horn | 810.5 121 -394.5 | box 801 114 -404 .. 819 134 -386 | The Frost Horn (frostpine) |
| let_down_bridge | 876.5 115 -298.5 | box 868 109 -302 .. 884 130 -290 | The Let-Down Bridge |
| bamboo_camp | 872.5 124 -210.5 | box 861 117 -222 .. 883 137 -200 | The Bamboo Camp (crown) |
| resin_camp | 783.5 120 -25.5 | box 770 115 -39 .. 796 135 -13 | The Resin Camp (sunscar) |
| ember_lift | 724.5 126 -106.5 | box 717 122 -115 .. 731 150 -99 | The Ember Lift |
| ledger_house | 705.5 132 -195.5 | box 693 127 -208 .. 717 147 -184 | The Ledger House (gloamwood) |
| root_door | 722.5 152 -195.5 | box 717 152 -201 .. 727 163 -189 | The Root Door (gloamwood) |
| stilt_house | 736.5 151 -287.5 | box 727 146 -298 .. 744 166 -283 | The Stilt House (brinefall) |
| root_arch | 788.5 155 -268.5 | box 786 151 -276 .. 797 166 -262 | The Root Arch |
| petal_shrine | 802.5 161 -232.5 | box 791 155 -244 .. 813 175 -222 | The Petal Shrine (blossom) |
| old_heart | 773.5 175 -190.5 | box 731 164 -238 .. 799 250 -170 | The Old Heart (blossom) |
| hazels_bower | 769.5 174 -185.5 | box 758 169 -197 .. 780 189 -175 | Old Hazel's Bower (blossom) |
| crown_bridge | 902.5 116 -198.5 | box 897 109 -205 .. 907 121 -194 | Crown Bridge |
| petal_bridge | 834.5 165 -195.5 | box 829 157 -201 .. 839 169 -192 | Petal Bridge |
| shrine_footbridge | 580.5 91 -187.5 | box 576 84 -193 .. 584 96 -184 | Shrine Footbridge |
| chimney_footbridge | 660.5 97 -206.5 | box 654 90 -211 .. 666 102 -203 | Chimney Footbridge |
| spill_bridge | 699.5 136 -211.5 | box 694 128 -218 .. 704 140 -206 | Spill Bridge |

## updraft

| id | at | | |
|---|---|---|---|
| sunscar_draft | 676.5 94 -83.5 | to 703.5 123 -76.5 | Sunscar Draft, level 12, rise 29, 3 from the plan's top |
| gloam_chimney | 663.5 97 -199.5 | to 691.5 133 -201.5 | Gloam Chimney, level 20, rise 36, 3 from the plan's top |
| heart_draft | 716.5 134 -175.5 | to 740.5 173 -191.5 | Heart Draft, level 30, rise 39, 0 from the plan's top |

## cast

| id | at | | |
|---|---|---|---|
| board_clerk | 655.5 96 -275.5 | faces west (yaw 90) | Pell Ardwin |
| woodwright | 671.5 97 -316.5 | faces east (yaw -90) | Tamsin Holt |
| archivist | 705.5 132 -192.5 | faces south (yaw 0) | Juniper Quell |
| heart_keeper | 774.5 174 -182.5 | faces east (yaw -90) | Old Hazel, the Heartwarden |
| isle-guide | 574.5 91 -199.5 | faces north (yaw 180) | Miss Canopy |

## footprint

| id | at | | |
|---|---|---|---|
| forage-isle.light | x 528..980 z -421..12 | y -50..246 | lowest block y -56 (falls into the void), 0.5 % of the columns start below -42 |

## pad

| id | at | | |
|---|---|---|---|
| forage-isle.return-platform | 556 89 -218 .. 558 89 -216 | slime | to 341.5 84 -210.5 (Forager's Leap) |
| origin_to_forage | target 559.5 90 -208 | unchanged | the landing |
| forage_to_origin | 556 89 -218 .. 558 89 -216 | slime | to 341.5 84 -210.5 (Forager's Leap) |

## rite table

| id | at | | |
|---|---|---|---|
| rituals.grove | 619.5 90 -146.5 | block (the prop's barrier) | fo_rite_table before the Wayshrine |

## gate

| id | at | | |
|---|---|---|---|
| gorge_bridge | box 872 112 -298 .. 880 126 -294 | level 12, opens crown, sunscar | turned back to 876.5 115 -298.5 |
| rangers_gate | box 703 105 -333 .. 706 113 -327 | level 5, opens frostpine | turned back to 701.5 106 -329.5 |
| root_arch | box 790 154 -272 .. 793 162 -266 | level 30, opens blossom, heart | turned back to 788.5 155 -268.5 |
| ember_lift | box 721 125 -109 .. 727 129 -105 | level 20, opens gloamwood, brinefall | turned back to 724.5 127 -101.5 |

## lift

| id | at | | |
|---|---|---|---|
| ember_lift | base 724.5 126 -106.5 | top 724.5 140 -108.5 | shaft 721 125 -109 .. 727 146 -105, level 20 |

## no fell

| id | at | | |
|---|---|---|---|
| old_heart | 737 -55 -238 .. 799 238 -173 | block box | the Old Heart's wood; 8 fellable trees stand in the box too: refuse only a walk past 96 logs |

## reserve

| id | at | | |
|---|---|---|---|
| heartroot_hollow | 724 150 -232 .. 790 176 -176 | sealed | door 724.5 155 -195.5 |

## district grid

| id | at | | |
|---|---|---|---|
| forage-districts.bin | origin 496 -56 -528, 72 x 39 x 70 cells of 8 | 2756 bytes (gzip) | frostpine 1859, blossom 751, sunscar 1549, elderwood 3387, gloamwood 586, brinefall 578, crown 1653 |

## camp

| id | at | | |
|---|---|---|---|
| forage_isle | 559.5 90 -208 | yaw -60.5 | the landing, looking at Miss Canopy |

## npc

| id | at | | |
|---|---|---|---|
| canopy_clerk | 785.5 116 -325.5 | faces north (yaw 180) | Hollis Frost (npcs.yml; the name and skin change in the Java round) |

## habitat

| id | at | | |
|---|---|---|---|
| elderwood | 38 disks | FOREST | Elderwood Vale: 97 % of its ground painted |
| frostpine | 18 disks | SNOW | Frostpine Ridge: 97 % of its ground painted |
| crown | 14 disks | JUNGLE | Canopy Crown: 97 % of its ground painted |
| sunscar | not painted | ANY | Sunscar Mesa: everyday pets from the surface (strict area, no zone = ANY; the live pets have no desert kind) |
| gloamwood | 19 disks | DARK | Gloamwood Hollow: 97 % of its ground painted |
| brinefall | 15 disks | SWAMP | Brinefall Mangroves: 97 % of its ground painted |
| blossom | 13 disks | FLOWER | Blossom Shelf: 97 % of its ground painted |

## strict area

| id | at | | |
|---|---|---|---|
| forage_1 | 752 -208 | r 176 | 90979 columns |
| forage_2 | 832 -256 | r 176 | 3881 columns |
| forage_3 | 672 -128 | r 176 | 2101 columns |
| forage_4 | 656 0 | r 164 | 140 columns |
| forage_5 | 624 -320 | r 132 | 95 columns |
