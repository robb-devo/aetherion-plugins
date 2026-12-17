# The life of the main island

Written by `AetherionHub/tools/mainisle/life.py` from the built island. Each NPC's posts (x y z, feet), its
day and its walks; the jar reads `quests-life.json`.

| id | trade | day | posts | walks |
|---|---|---|---|---|
| auction_house | auctioneer | stays | main 21.5 78 -169.5 (ledger, look) | 0 |
| bazaar | bazaar keeper | stays | main 43.5 78 -169.5 (arrange, count) | 0 |
| beekeeper | beekeeper | homebody | main 254.5 73 -133.5 (smoke_bees, look); home 248.5 73 -141.5 (-) | 1 |
| bench_cynic | bench philosopher | idler | main 32.5 78 -161.5 (read, look); break 29.5 79 -157.5 (eat, look); evening 20.5 78 -228.5 (drink, chat); home 52.5 78 -163.5 (-) | 4 |
| bookie | bookie | worker | main 30.5 78 -120.5 (ledger, chat); break 30.5 78 -145.5 (eat, look); evening 23.5 78 -229.5 (drink, chat); home 25.5 78 -109.5 (-) | 4 |
| booster_tutor | smith | worker | main 24.5 78 -93.5 (hammer, sharpen); work 29.5 78 -90.5 (sharpen, hammer); break 31.5 72 -60.5 (eat, look); home 32.5 78 -94.5 (-) | 5 |
| chicken_keeper | hen keeper | worker | main -174.5 71 110.5 (feed_hens, look); work -174.5 71 115.5 (feed_hens); break -190.5 71 101.5 (eat, look); home -190.5 71 110.5 (-) | 5 |
| court_watch (ambient) | night watch | watch | main 36.5 79 -156.5 (look, ring_bell); home 59.5 78 -163.5 (-); watch1 20.5 78 -156.5 (look, ring_bell); watch2 36.5 78 -140.5 (look, ring_bell); watch3 52.5 78 -156.5 (look, ring_bell) | 8 |
| court_water (ambient) | water carrier | worker | main 28.5 79 -150.5 (draw, look); break 34.5 78 -145.5 (eat, look); evening 21.5 78 -233.5 (drink, chat); home 10.5 78 -127.5 (-) | 4 |
| crane_hand | crane hand | worker | main 93.5 65 -297.5 (carry, sack); work 87.5 65 -300.5 (carry, look); break 61.5 65 -292.5 (eat, look); evening 59.5 65 -283.5 (drink, chat); home 98.5 65 -290.5 (-) | 7 |
| dock_scaler | fish scaler | worker | main -24.5 65 -297.5 (gut_fish, look); work -32.5 65 -289.5 (gut_fish); evening 57.5 65 -287.5 (drink, chat); home -21.5 65 -291.5 (-) | 5 |
| dockhand | dock hand | worker | main 10.5 65 -297.5 (carry, sack); work 8.5 65 -301.5 (sack, carry); break 33.5 65 -286.5 (eat, look); evening 57.5 65 -285.5 (drink, chat); home 10.5 65 -290.5 (-) | 7 |
| dust | road mender | worker | main 27.5 72 -57.5 (sweep, carry); home 31.5 78 -80.5 (-) | 1 |
| egon | harbour steward | stays | main 40.5 65 -331.5 (look, ledger, spyglass) | 0 |
| farmer | farmer and stable keeper | homebody | main -198.5 71 121.5 (sack, carry, look); home -215.5 71 118.5 (-) | 1 |
| fence | fence | stays | main -25.5 78 -122.5 (count, look) | 0 |
| fisher | fisherman | fisher | main -76.5 65 -371.5 (mend_net, look); work -74.5 64 -365.5 (haul_net, mend_net); home -84.5 67 -375.5 (-) | 3 |
| fishmonger | fishmonger | stays | main -36.5 65 -295.5 (serve, arrange, gut_fish) | 0 |
| foreman | mine foreman | stays | main 20.5 81 88.5 (ledger, look) | 0 |
| fry_gossip | fry cook and gossip | worker | main -47.5 65 -289.5 (chat, eat); work -40.5 65 -289.5 (chat, look); evening 57.5 65 -283.5 (drink, chat); home -44.5 65 -269.5 (-) | 5 |
| gear_trader | gear trader | stays | main 62.5 78 -227.5 (arrange, polish) | 0 |
| gull_angler (ambient) | angler | worker | main -69.5 63 -364.5 (fish_line, look); break -105.5 67 -393.5 (eat, look); home -88.5 67 -365.5 (-) | 2 |
| gull_gutter (ambient) | fish gutter | worker | main -92.5 67 -368.5 (gut_fish, carry); break -103.5 67 -395.5 (eat, look); home -89.5 67 -364.5 (-) | 2 |
| gull_netmender (ambient) | net mender | worker | main -75.5 65 -381.5 (mend_net, haul_net); break -107.5 67 -395.5 (eat, look); home -83.5 67 -377.5 (-) | 2 |
| harbourmaster | harbourmaster | worker | main 30.5 65 -290.5 (ledger, spyglass); work 40.5 65.5 -292.5 (spyglass, look); break 35.5 65 -288.5 (eat, look); evening 61.5 65 -284.5 (drink, chat); home 19.5 65 -287.5 (-) | 7 |
| hermit | hermit | stays | main -289.5 70 -310.5 (read, chop) | 0 |
| isle_clerk | isle clerk | stays | main -4.5 78 -149.5 (ledger, read) | 0 |
| lamp_lighter | lamplighter | lamps | main 22.5 65 -275.5 (polish, look); home 12.5 65 -272.5 (-); lamp1 17.5 65 -276.5 (light_lamp); lamp2 3.5 65 -276.5 (light_lamp); lamp3 13.5 65 -294.5 (light_lamp); lamp4 22.5 65 -293.5 (light_lamp); lamp5 23.5 65 -300.5 (light_lamp) | 12 |
| larder | innkeeper | innkeeper | main 30.5 78 -235.5 (sack, carry, look); evening 23.5 78 -231.5 (serve, drink) | 1 |
| lark | pet keeper | stays | main -193.5 71 82.5 (look, feed_hens) | 0 |
| ledger | registrar | stays | main 10.5 79 -163.5 (ledger, count) | 0 |
| lighthouse_keeper | lighthouse keeper | stays | main 112.5 75 -473.5 (polish, spyglass, look) | 0 |
| liquidator | crystal liquidator | stays | main 15.5 78 -147.5 (count, polish) | 0 |
| lost_tourist | tourist | tourist | main 55.5 78 -217.5 (read, look); sights 44.5 78 -256.5 (look, spyglass); evening 22.5 78 -227.5 (drink, chat) | 3 |
| lumberjack | woodcutter | homebody | main 234.5 71 -195.5 (chop, carry) | 0 |
| market_porter (ambient) | porter | worker | main 38.5 78 -230.5 (sack, carry); break 55.5 80 -223.5 (eat, look); home 51.5 78 -212.5 (-) | 2 |
| merchant | merchant | stays | main -3.5 65 -296.5 (count, arrange, carry) | 0 |
| mushroom_forager | forager | stays | main 305.5 84 -195.5 (forage, look) | 0 |
| ore_ledger | assayer | stays | main 38.5 81 89.5 (weigh, ledger) | 0 |
| painter | painter | worker | main 46.5 78 -256.5 (paint, look); break 53.5 78 -221.5 (eat, look); evening 18.5 78 -230.5 (drink, chat); home 76.5 78 -226.5 (-) | 4 |
| pet_scout | pet scout | homebody | main -169.5 71 93.5 (look, read) | 0 |
| quarry_broker | quarry broker | stays | main 26.5 81 105.5 (weigh, count) | 0 |
| quartermaster | quartermaster | stays | main 18.5 78 -132.5 (ledger, arrange) | 0 |
| quay_porter (ambient) | porter | worker | main -1.5 65 -278.5 (sack, carry); break 37.5 65 -286.5 (eat, look); evening 59.5 65 -285.5 (drink, chat); home -5.5 65 -269.5 (-) | 4 |
| rivet | shipwright | worker | main 112.5 65 -294.5 (hammer, saw); work 111.5 65 -286.5 (saw, hammer); break 65.5 65 -292.5 (eat, look); evening 61.5 65 -282.5 (drink, chat); home 99.5 65 -289.5 (-) | 7 |
| rook | chess hustler | idler | main 47.5 78 -145.5 (read, look); break 40.5 78 -155.5 (eat, look); evening 20.5 78 -231.5 (drink, chat); home 53.5 78 -166.5 (-) | 4 |
| shanty_busker | busker | busker | main 50.5 65 -295.5 (music, look); evening 61.5 65 -288.5 (music, drink); home 53.5 65 -272.5 (-) | 3 |
| slag_poet | slag poet | stays | main 53.5 81 96.5 (read, look) | 0 |
| stall_bread (ambient) | baker | baker | main 42.5 78 -231.5 (arrange, serve, carry); break 57.5 78 -221.5 (eat, look); home 39.5 78 -213.5 (-) | 3 |
| stall_candles (ambient) | chandler | keeper | main 68.5 78 -218.5 (arrange, count, polish); break 57.5 79 -223.5 (eat, look); home 64.5 78 -210.5 (-) | 2 |
| stall_cloth (ambient) | clothier | keeper | main 48.5 78 -218.5 (arrange, count, serve); break 55.5 78 -219.5 (eat, look); home 50.5 78 -210.5 (-) | 2 |
| stall_fish (ambient) | fishwife | baker | main 52.5 65 -288.5 (serve, gut_fish, arrange); break 45.5 65 -288.5 (eat, look); home 60.5 65 -270.5 (-) | 3 |
| stall_herbs (ambient) | herb seller | keeper | main 42.5 78 -218.5 (arrange, serve, read); break 53.5 79 -223.5 (eat, look); home 40.5 78 -213.5 (-) | 2 |
| stall_pots (ambient) | potter | keeper | main 68.5 78 -231.5 (arrange, serve, polish); break 57.5 78 -219.5 (eat, look); home 77.5 78 -227.5 (-) | 2 |
| stall_produce (ambient) | greengrocer | stays | main 52.5 65 -283.5 (arrange, serve) | 0 |
| stall_spice (ambient) | spice seller | keeper | main 62.5 78 -218.5 (arrange, serve, count); break 53.5 78 -219.5 (eat, look); home 57.5 78 -210.5 (-) | 2 |
| street_sweeper | street sweeper | sweeper | main 70.5 65 -297.5 (sweep); break 63.5 65 -294.5 (eat, look); evening 61.5 65 -286.5 (drink, chat); home 70.5 65 -290.5 (-); sweep1 58.5 65 -297.5 (sweep); sweep2 70.5 65 -285.5 (sweep) | 10 |
| surveyor | surveyor | stays | main 32.5 81 256.5 (look, ledger) | 0 |
| timber_clerk | timber clerk | stays | main 209.5 71 -190.5 (ledger, look) | 0 |
| town_crier | town crier | crier | main 42.5 65 -283.5 (ring_bell, announce); work 46.5 65 -301.5 (ring_bell, announce); evening 59.5 65 -287.5 (drink, chat); home 52.5 65 -272.5 (-) | 4 |
| trader | trader | stays | main 48.5 78 -227.5 (arrange, serve, count) | 0 |
| vince | casino host | stays | main 37.5 78 -137.5 (count, look) | 0 |

## Ambient cast

| id | name | title | skin | from |
|---|---|---|---|---|
| court_watch | Warden Brisk | Night Watch | life_watch | derived |
| court_water | Jory Well | Water Carrier | life_carrier | derived |
| gull_angler | Sal Brine | Angler | life_fisher | derived |
| gull_gutter | Rook Haddock | Fish Gutter | life_gutter | derived |
| gull_netmender | Pell Knotley | Net Mender | life_netmender | derived |
| market_porter | Big Ned | Porter | life_porter | derived |
| quay_porter | Corra Hale | Porter | life_docker | derived |
| stall_bread | Tam Loaf | Baker | life_baker | stall 0 |
| stall_candles | Lumi Wax | Chandler | life_chandler | stall 5 |
| stall_cloth | Ida Bolt | Clothier | life_clothier | stall 1 |
| stall_fish | Bess Gurnard | Fishwife | life_fishwife | stall stall_fish |
| stall_herbs | Old Yarrow | Herb Seller | life_herbalist | stall 4 |
| stall_pots | Mab Kiln | Potter | life_potter | stall 3 |
| stall_produce | Nell Parsley | Greengrocer | life_grocer | stall stall_produce |
| stall_spice | Amon Pepper | Spice Seller | life_spicer | stall 2 |

## Events

| id | actor | hours | note |
|---|---|---|---|
| dropped_crate | dockhand | 1000-11500 | a crate slips off the dock hand's shoulder; a player who lifts it (clicks it) gets his thanks and a few coins; nobody comes: he heaves it up himself |
| runaway_hen | chicken_keeper | 1000-11500 | a hen gets out of the coop and runs; a player who catches it (clicks it) brings it back; nobody does: it wanders home |
| catch_in | stall_fish | 22500-2500 | at first light the catch comes in: a call, fish on the tables, people come to look; a player who comes by gets a fish |
| street_song | shanty_busker | 6000-11500 | the busker strikes up a song; the people near come and stand round; a player who listened to the end and claps (clicks him) gets a share of the hat and an encore |
| crier_news | town_crier | 1000-11500 | the crier rings his bell and cries the island's real news: who came ashore today, how many are about, the weather, the hour |
