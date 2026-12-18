# The life of the main island

Written by `AetherionHub/tools/mainisle/life.py` from the built island. Each NPC's posts (x y z, feet), its
day and its walks; the jar reads `quests-life.json`.

| id | trade | day | posts | walks |
|---|---|---|---|---|
| apprentice (ambient) | shipwright's apprentice | worker | main 114.5 65 -293.5 (look); break 70.5 65 -274.5 (look); home 68.5 65 -269.5 (-); hull 116.5 65 -296.5 (saw, plane, tar) | 3 |
| auction_house | auctioneer | stays | main 22.5 78 -180.5 (ledger, look) | 0 |
| bazaar | bazaar keeper | stays | main 64.5 78 -169.5 (arrange, count) | 0 |
| beekeeper | beekeeper | homebody | main 254.5 73 -133.5 (look); home 256.5 73 -142.5 (-) | 1 |
| bench_cynic | bench philosopher | idler | main 17.5 78 -146.5 (look); break 32.5 78 -146.5 (eat, look); evening 21.5 78 -235.5 (drink, chat); home -4.5 78 -126.5 (-) | 4 |
| bookie | bookie | stays | main 60.5 78 -129.5 (ledger) | 0 |
| booster_tutor | smith | smith | main 37.5 78 -94.5 (hammer, sharpen); home 37.5 78 -90.5 (-) | 1 |
| chicken_keeper | hen keeper | worker | main -174.5 71 110.5 (look); work -174.5 71 115.5 (feed_hens); break -190.5 71 101.5 (look); home -171.5 71 70.5 (-) | 5 |
| citizen_captain (ambient) | retired captain | citizen | main -56.5 78 -216.5 (read, look); break -4.5 78 -197.5 (eat, look); evening 19.5 78 -237.5 (drink, chat); home -57.5 78 -216.5 (-) | 6 |
| citizen_gardener (ambient) | gardener | citizen | main -30.5 78 -114.5 (look); break -30.5 78 -153.5 (eat, look); sights 29.5 79 -157.5 (look); home -27.5 78 -113.5 (-) | 5 |
| citizen_mason (ambient) | stonemason | citizen | main -7.5 78 -114.5 (hammer, look, eat); break 35.5 79 -157.5 (drink, look); sights 36.5 79 -150.5 (look); home -3.5 78 -113.5 (-) | 5 |
| citizen_scribe (ambient) | scribe | citizen | main -58.5 78 -184.5 (read, ledger, look); break -30.5 78 -153.5 (eat, look); home -58.5 78 -191.5 (-) | 3 |
| citizen_widow (ambient) | townswoman | citizen | main -36.5 78 -203.5 (look, eat); break -5.5 78 -199.5 (look); evening 23.5 78 -239.5 (drink, chat); home -31.5 78 -202.5 (-) | 6 |
| court_water (ambient) | water carrier | worker | main 27.5 78 -158.5 (draw, look); break 37.5 78 -158.5 (drink, look); home 6.5 78 -114.5 (-) | 2 |
| craft_carpenter (ambient) | carpenter | worker | main 87.5 78 -168.5 (saw, hammer, carry); break 62.5 78 -176.5 (eat, look); evening 25.5 78 -239.5 (drink, chat); home 83.5 78 -169.5 (-) | 4 |
| craft_cooper (ambient) | cooper | worker | main -31.5 78 -195.5 (hammer, carry, saw); break -4.5 78 -197.5 (eat, look); evening 21.5 78 -237.5 (drink, chat); home -32.5 78 -191.5 (-) | 4 |
| crane_hand | crane hand | worker | main 93.5 65 -297.5 (carry, sack); work 87.5 65 -300.5 (carry, look); break 61.5 65 -292.5 (look); home 73.5 65 -272.5 (-) | 5 |
| customs_officer (ambient) | customs officer | clerk | main 75.5 65 -287.5 (ledger, count, look); break 65.5 65 -292.5 (eat, look); home 71.5 65 -282.5 (-) | 2 |
| dock_scaler | fish scaler | worker | main -24.5 65 -297.5 (look); work -32.5 65 -289.5 (gut_fish); break 4.5 65 -280.5 (drink, look); home 74.5 65 -269.5 (-) | 5 |
| dockhand | dock hand | worker | main 10.5 65 -297.5 (carry, sack); work 8.5 65 -301.5 (sack, carry); break 6.5 65 -282.5 (drink, look); home 74.5 65 -270.5 (-) | 5 |
| dust | road mender | worker | main 27.5 72 -57.5 (sweep, carry); break 16.5 78 -96.5 (eat, look); home 64.5 78 -92.5 (-) | 2 |
| egon | harbour steward | inside | main 40.5 65 -331.5 (look, spyglass); home 65.5 65 -271.5 (-) | 1 |
| farmer | farmer and stable keeper | inside | main -183.5 71 128.5 (sack, carry, look); home -184.5 71 109.5 (-) | 1 |
| farmhand (ambient) | farmhand | worker | main -185.5 71 117.5 (carry, look); break -188.5 71 103.5 (eat, look); home -207.5 71 155.5 (-) | 2 |
| fence | fence | stays | main -56.5 78 -127.5 (count, look) | 0 |
| fisher | fisherman | fisher | main -76.5 65 -371.5 (look); work -74.5 64 -365.5 (mend_net); home -99.5 67 -370.5 (look) | 3 |
| fishmonger | fishmonger | inside | main -36.5 65 -295.5 (look); home 66.5 65 -271.5 (-) | 1 |
| foreman | mine foreman | inside | main 13.5 81 86.5 (ledger, look); home 11.5 81 90.5 (-) | 1 |
| fry_gossip | fry cook and gossip | worker | main -47.5 65 -289.5 (look); work -40.5 65 -289.5 (look); break 8.5 65 -280.5 (drink, look); home 69.5 65 -272.5 (-) | 5 |
| gate_guard (ambient) | gate guard | guard | main 36.5 78 -242.5 (look); change 34.5 78 -239.5 (look, chat); home 26.5 78 -247.5 (-) | 3 |
| gear_trader | gear trader | inside | main 52.5 78 -92.5 (arrange, polish); home 49.5 78 -91.5 (-) | 1 |
| gull_angler (ambient) | angler | worker | main -69.5 63 -364.5 (fish_line, look); break -96.5 67 -373.5 (eat, look); home -105.5 67 -360.5 (-) | 2 |
| gull_caulker (ambient) | boat caulker | worker | main -73.5 65 -386.5 (look); break -98.5 67 -370.5 (eat, look); home -102.5 67 -393.5 (-) | 2 |
| gull_gutter (ambient) | fish gutter | worker | main -82.5 67 -357.5 (gut_fish, carry); break -96.5 67 -371.5 (look); home -92.5 67 -349.5 (-) | 2 |
| gull_netmender (ambient) | net mender | worker | main -89.5 67 -379.5 (mend_net); break -99.5 67 -373.5 (eat, look); home -100.5 67 -383.5 (-) | 2 |
| gull_rower_a (ambient) | fisherman | boat | main -75.5 65 -381.5 (mend_net, look); home -114.5 67 -381.5 (-); jetty -63.5 64 -370.5 (look); boat -63.5 64 -370.5 (look, haul_net); catch -87.5 67 -369.5 (carry); smokehouse -87.5 67 -369.5 (gut_fish) | 10 |
| gull_rower_b (ambient) | fisherwoman | boat | main -75.5 65 -379.5 (mend_net, look); home -104.5 67 -352.5 (-); jetty -60.5 64 -372.5 (look); boat -60.5 64 -372.5 (look, haul_net); catch -87.5 67 -369.5 (carry); smokehouse -87.5 67 -369.5 (gut_fish) | 10 |
| harbour_cooper (ambient) | cooper | worker | main 119.5 65 -269.5 (hammer, carry, saw); break 72.5 65 -275.5 (eat, look); home 114.5 65 -270.5 (-) | 2 |
| harbour_publican (ambient) | tavern keeper | publican | main 55.5 65 -289.5 (serve, polish, count) | 0 |
| harbourmaster | harbourmaster | inside | main 22.5 65 -285.5 (ledger); home 20.5 65 -282.5 (-) | 1 |
| hermit | hermit | inside | main -289.5 70 -310.5 (look); home -294.5 70 -312.5 (look); light_fire -285.5 70 -310.5 (look); tune -285.5 70 -310.5 (music) | 4 |
| isle_clerk | isle clerk | stays | main 58.5 78 -195.5 (ledger, read) | 0 |
| journeyman (ambient) | journeyman smith | nightshift | main 37.5 78 -96.5 (hammer, sharpen); work 34.5 78 -97.5 (sharpen, hammer); home 51.5 78 -114.5 (-) | 3 |
| keep_apothecary (ambient) | apothecary | shop | main 43.5 78 -211.5 (arrange, serve, polish); evening 25.5 78 -227.5 (drink, chat); home 39.5 78 -207.5 (-) | 3 |
| keep_baker (ambient) | baker | baker | main 60.5 78 -209.5 (arrange, serve, carry); break 53.5 79 -223.5 (look); home 64.5 78 -206.5 (-) | 3 |
| keep_books (ambient) | bookseller | shop | main 42.5 78 -197.5 (read, arrange, ledger); evening 26.5 78 -233.5 (drink, chat); home 47.5 78 -198.5 (-) | 3 |
| keep_butcher (ambient) | butcher | shop | main 78.5 78 -229.5 (serve, arrange, gut_fish); evening 57.5 65 -289.5 (drink, chat); home 82.5 78 -228.5 (-) | 3 |
| keep_clock (ambient) | clockmaker | shop | main 22.5 78 -191.5 (polish, arrange, ledger); evening 23.5 78 -237.5 (drink, chat); home 20.5 78 -194.5 (-) | 3 |
| keep_cobbler (ambient) | cobbler | shop | main -33.5 78 -166.5 (hammer, arrange, serve); evening 10.5 78 -90.5 (drink, chat); home -30.5 78 -168.5 (-) | 3 |
| keep_jeweller (ambient) | jeweller | shop | main 23.5 78 -202.5 (polish, arrange, count); evening 25.5 78 -235.5 (drink, chat); home 17.5 78 -201.5 (-) | 3 |
| keep_potter (ambient) | potter | shop | main -25.5 78 -151.5 (arrange, serve, polish); evening 11.5 78 -92.5 (drink, chat); home -22.5 78 -146.5 (-) | 3 |
| keep_saddler (ambient) | saddler | shop | main -57.5 78 -149.5 (arrange, polish, serve); home -50.5 78 -146.5 (-) | 1 |
| keep_tailor (ambient) | tailor | shop | main -18.5 78 -129.5 (arrange, count, serve); evening 12.5 78 -95.5 (drink, chat); home -23.5 78 -130.5 (-) | 3 |
| lamp_lighter | lamplighter | lamps | main 22.5 65 -275.5 (look); home 65.5 65 -267.5 (-); lamp_01_on 35.5 68.5 -270.5 (light_lamp); lamp_01_off 35.5 68.5 -270.5 (light_lamp); lamp_02_on 35.5 68.5 -270.5 (light_lamp); lamp_02_off 35.5 68.5 -270.5 (light_lamp); lamp_03_on 28.5 68.5 -270.5 (light_lamp); lamp_03_off 28.5 68.5 -270.5 (light_lamp); lamp_04_on 29.5 71.5 -263.5 (light_lamp); lamp_04_off 29.5 71.5 -263.5 (light_lamp); lamp_05_on 22.5 65 -293.5 (light_lamp); lamp_05_off 22.5 65 -293.5 (light_lamp); lamp_06_on 23.5 65 -300.5 (light_lamp); lamp_06_off 23.5 65 -300.5 (light_lamp); lamp_07_on 12.5 65 -292.5 (light_lamp); lamp_07_off 12.5 65 -292.5 (light_lamp); lamp_08_on 8.5 65 -300.5 (light_lamp); lamp_08_off 8.5 65 -300.5 (light_lamp); lamp_09_on -2.5 65 -300.5 (light_lamp); lamp_09_off -2.5 65 -300.5 (light_lamp); lamp_10_on -7.5 65 -294.5 (light_lamp); lamp_10_off -7.5 65 -294.5 (light_lamp) | 43 |
| lamplighter_town (ambient) | lamplighter | lamps | main 29.5 79 -149.5 (look); home 29.5 78 -114.5 (-); lamp_01_on 60.5 78 -216.5 (light_lamp); lamp_01_off 60.5 78 -216.5 (light_lamp); lamp_02_on 48.5 78 -215.5 (light_lamp); lamp_02_off 48.5 78 -215.5 (light_lamp); lamp_03_on 36.5 78 -195.5 (light_lamp); lamp_03_off 36.5 78 -195.5 (light_lamp); lamp_04_on 28.5 78 -194.5 (light_lamp); lamp_04_off 28.5 78 -194.5 (light_lamp); lamp_05_on 27.5 78 -199.5 (light_lamp); lamp_05_off 27.5 78 -199.5 (light_lamp); lamp_06_on 55.5 78 -188.5 (light_lamp); lamp_06_off 55.5 78 -188.5 (light_lamp); lamp_07_on 76.5 78 -200.5 (light_lamp); lamp_07_off 76.5 78 -200.5 (light_lamp) | 30 |
| landlady (ambient) | landlady | publican | main 70.5 65 -268.5 (serve, count); home 67.5 65 -270.5 (-) | 1 |
| larder | innkeeper | inside | main 19.5 78 -231.5 (look) | 0 |
| lark | pet keeper | inside | main -203.5 71 82.5 (look); home -202.5 71 81.5 (-) | 1 |
| ledger | registrar | stays | main -1.5 79 -163.5 (ledger, count) | 0 |
| librarian (ambient) | librarian | clerk | main 58.5 78 -149.5 (read, arrange); break 39.5 78 -153.5 (eat, look); home 67.5 78 -152.5 (-) | 2 |
| lighthouse_keeper | lighthouse keeper | inside | main 112.5 75 -473.5 (spyglass, look); home 121.5 75 -481.5 (-); light_up 110.5 75 -479.5 (light_lamp); put_out 110.5 75 -479.5 (light_lamp) | 3 |
| liquidator | crystal liquidator | stays | main 40.5 78 -180.5 (count, polish) | 0 |
| lost_tourist | tourist | tourist | main 55.5 78 -217.5 (look); sights 44.5 78 -256.5 (look, spyglass); evening 23.5 78 -231.5 (drink, chat) | 3 |
| lumberjack | woodcutter | homebody | main 234.5 71 -195.5 (chop, carry); home 226.5 71 -196.5 (look) | 1 |
| market_porter (ambient) | porter | worker | main 44.5 78 -229.5 (sack, carry); break 51.5 78 -222.5 (look, chat); home 84.5 78 -194.5 (-) | 2 |
| merchant | merchant | inside | main -8.5 65 -286.5 (count, arrange, carry); home -7.5 65 -281.5 (-) | 1 |
| miller (ambient) | miller | worker | main -230.5 71 110.5 (sack, carry, look); break -203.5 71 99.5 (drink, look); home -234.5 71 110.5 (-) | 2 |
| mushroom_forager | forager | stays | main 305.5 84 -195.5 (forage, look) | 0 |
| net_maker (ambient) | net maker | worker | main -21.5 65 -268.5 (mend_net); break 15.5 65 -272.5 (eat, look); evening 64.5 65 -289.5 (drink, chat); home -26.5 65 -269.5 (-) | 4 |
| ore_ledger | assayer | inside | main 47.5 81 89.5 (weigh, ledger); home 44.5 81 88.5 (-) | 1 |
| painter | painter | worker | main 46.5 78 -256.5 (paint, look); break 53.5 78 -221.5 (look, chat); evening 25.5 78 -231.5 (drink, chat); home 3.5 78 -226.5 (-) | 4 |
| pet_scout | pet scout | homebody | main -169.5 71 93.5 (look, read); home -176.5 71 82.5 (-) | 1 |
| quarry_broker | quarry broker | inside | main 26.5 81 105.5 (look); home 18.5 81 94.5 (look) | 1 |
| quartermaster | quartermaster | stays | main 8.5 78 -128.5 (ledger, arrange) | 0 |
| quay_porter (ambient) | porter | worker | main 99.5 65 -295.5 (sack, carry); break 74.5 65 -275.5 (eat, look); home 69.5 65 -270.5 (-) | 2 |
| recruit_a (ambient) | recruit | drill | main 48.5 85 182.5 (drill, look); break 44.5 85 207.5 (eat, look); home 44.5 85 185.5 (look) | 2 |
| recruit_b (ambient) | recruit | drill | main 48.5 85 187.5 (drill, look); break 44.5 85 208.5 (eat, look); home 44.5 85 186.5 (look) | 2 |
| rivet | shipwright | inside | main 114.5 65 -287.5 (look); home 71.5 65 -268.5 (-); hull 112.5 65 -296.5 (adze, caulk, bore) | 2 |
| rook | chess hustler | idler | main 47.5 78 -145.5 (look); break 39.5 78 -153.5 (eat, look); evening 23.5 78 -235.5 (drink, chat); home 82.5 78 -106.5 (-) | 4 |
| sailmaker (ambient) | sailmaker | worker | main -15.5 65 -268.5 (mend_sail, carry); break 15.5 65 -272.5 (eat, look); home -13.5 65 -271.5 (-) | 2 |
| sawyer (ambient) | sawyer | worker | main 192.5 71 -193.5 (saw, carry, chop); break 211.5 71 -191.5 (eat, look); home 189.5 71 -194.5 (-) | 2 |
| shanty_busker | busker | busker | main 50.5 65 -295.5 (music, look); home 67.5 65 -268.5 (-) | 1 |
| ship_chandler (ambient) | ship's chandler | shop | main -22.5 65 -290.5 (arrange, count, serve); evening 61.5 65 -289.5 (drink, chat); home -23.5 65 -282.5 (-) | 3 |
| slag_poet | slag poet | stays | main 53.5 81 96.5 (look) | 0 |
| stable_hand (ambient) | stable hand | worker | main 38.5 78 -82.5 (carry, look); break 37.5 78 -103.5 (eat, look); home 31.5 78 -81.5 (-) | 2 |
| stall_brine | salt seller | keeper | main 12.5 65 -284.5 (arrange, serve, count); break 4.5 65 -282.5 (drink, look); home 73.5 65 -271.5 (-) | 2 |
| stall_cloth (ambient) | clothier | keeper | main 70.5 78 -236.5 (arrange, count, serve); break 57.5 78 -221.5 (look, chat); evening 22.5 78 -229.5 (drink, chat); home 79.5 78 -146.5 (-) | 4 |
| stall_crumb | baker | baker | main 0.5 65 -284.5 (arrange, serve, count); break 6.5 65 -278.5 (drink, look); home 70.5 65 -272.5 (-) | 3 |
| stall_flowers (ambient) | flower seller | keeper | main 71.5 78 -219.5 (arrange, serve, polish); break 55.5 78 -219.5 (look, chat); evening 24.5 78 -229.5 (drink, chat); home 84.5 78 -122.5 (-) | 4 |
| stall_gear (ambient) | tinker | keeper | main 62.5 78 -231.5 (arrange, polish, count); break 55.5 80 -223.5 (look, chat); home 19.5 78 -238.5 (-) | 2 |
| stall_honey (ambient) | honey seller | keeper | main 38.5 78 -220.5 (arrange, serve, count); break 53.5 78 -219.5 (look, chat); evening 22.5 78 -233.5 (drink, chat); home -22.5 78 -201.5 (-) | 4 |
| stall_produce (ambient) | greengrocer | keeper | main 48.5 78 -231.5 (arrange, serve, carry); break 57.5 79 -223.5 (look, chat); home -33.5 78 -226.5 (-) | 2 |
| stall_tack | seller of odds and ends | keeper | main 6.5 65 -273.5 (arrange, count, polish); break 8.5 65 -282.5 (drink, look); home 73.5 65 -268.5 (-) | 2 |
| street_sweeper | street sweeper | sweeper | main 70.5 65 -297.5 (sweep); break 63.5 65 -294.5 (look); home 68.5 65 -267.5 (-); sweep1 58.5 65 -297.5 (sweep); sweep2 82.5 65 -297.5 (sweep) | 8 |
| surveyor | surveyor | inside | main 32.5 81 256.5 (look); home 29.5 81 257.5 (-) | 1 |
| tavern_keeper (ambient) | tavern keeper | publican | main 5.5 78 -95.5 (serve, polish, count) | 0 |
| timber_clerk | timber clerk | inside | main 209.5 71 -198.5 (ledger, look); home 212.5 71 -197.5 (-) | 1 |
| town_crier | town crier | crier | main 42.5 65 -283.5 (ring_bell, announce); work 46.5 65 -301.5 (ring_bell, announce); home 68.5 65 -272.5 (-) | 2 |
| trader | trader | inside | main -15.5 78 -223.5 (arrange, serve, count); home -20.5 78 -226.5 (-) | 1 |
| vince | casino host | stays | main 39.5 78 -126.5 (count, look) | 0 |
| warehouse_keeper (ambient) | warehouse keeper | worker | main 95.5 65 -281.5 (ledger, carry, count); break 72.5 65 -275.5 (eat, look); evening 59.5 65 -287.5 (drink, chat); home 101.5 65 -282.5 (-) | 4 |
| watch_north (ambient) | night watch | watch | main 28.5 78 -242.5 (look); change 30.5 78 -239.5 (look, chat); home 25.5 78 -247.5 (-); watch1 12.5 78 -242.5 (look, ring_bell); watch2 28.5 78 -226.5 (look); watch3 44.5 78 -242.5 (look, ring_bell) | 11 |
| watch_south (ambient) | night watch | watch | main 16.5 78 -77.5 (look, ring_bell); home 28.5 78 -71.5 (-); watch1 32.5 78 -77.5 (look); watch2 0.5 78 -79.5 (look, ring_bell); watch3 18.5 78 -93.5 (look, ring_bell) | 8 |

## Ambient cast

| id | name | title | skin | from |
|---|---|---|---|---|
| apprentice | Nico Adze | Shipwright's Apprentice | life_apprentice | people.py |
| citizen_captain | Old Captain Brack | Retired Captain | life_captain | people.py |
| citizen_gardener | Rosalind Thorne | Gardener | life_gardener | people.py |
| citizen_mason | Bram Ashlar | Stonemason | life_mason | people.py |
| citizen_scribe | Edwin Scrivener | Scribe | life_scribe | people.py |
| citizen_widow | Widow Marrow | Townswoman | life_widow | people.py |
| court_water | Jory Well | Water Carrier | life_carrier | derived |
| craft_carpenter | Ewan Joist | Carpenter | life_carpenter | people.py |
| craft_cooper | Hilde Stave | Cooper | life_cooper | people.py |
| customs_officer | Barnabas Seal | Customs Officer | life_customs | people.py |
| farmhand | Lene Furrow | Farmhand | life_farmhand | people.py |
| gate_guard | Piet Halberd | Gate Guard | life_gate_guard | people.py |
| gull_angler | Sal Brine | Angler | life_fisher | derived |
| gull_caulker | Bram Pitch | Boat Caulker | life_docker | stage note |
| gull_gutter | Rook Haddock | Fish Gutter | life_gutter | stage note |
| gull_netmender | Pell Knotley | Net Mender | life_netmender | stage note |
| gull_rower_a | Ivo Gaff | Fisherman | life_rower_ivo | people.py |
| gull_rower_b | Kerra Sprat | Fisherwoman | life_rower_kerra | people.py |
| harbour_cooper | Hamish Hoop | Cooper | life_harbour_cooper | people.py |
| harbour_publican | Old Pike | Tavern Keeper | life_harbour_publican | people.py |
| journeyman | Corwin Ash | Journeyman Smith | life_journeyman | people.py |
| keep_apothecary | Ilse Mortar | Apothecary | life_apothecary | people.py |
| keep_baker | Hesper Crust | Baker | life_town_baker | people.py |
| keep_books | Quentin Folio | Bookseller | life_bookseller | people.py |
| keep_butcher | Magda Cleaver | Butcher | life_butcher | people.py |
| keep_clock | Ottilie Spring | Clockmaker | life_clockmaker | people.py |
| keep_cobbler | Jory Welt | Cobbler | life_cobbler | people.py |
| keep_jeweller | Sabine Facet | Jeweller | life_jeweller | people.py |
| keep_potter | Aldo Slip | Potter | life_town_potter | people.py |
| keep_saddler | Gideon Strap | Saddler | life_saddler | people.py |
| keep_tailor | Perrin Hem | Tailor | life_tailor | people.py |
| lamplighter_town | Nell Taper | Lamplighter | life_lamplighter | people.py |
| landlady | Mother Hulda | Landlady | life_landlady | people.py |
| librarian | Agathe Vellum | Librarian | life_librarian | people.py |
| market_porter | Big Ned | Porter | life_porter | derived |
| miller | Bertram Grist | Miller | life_miller | people.py |
| net_maker | Ansel Mesh | Net Maker | life_net_maker | people.py |
| quay_porter | Corra Hale | Porter | life_docker | derived |
| recruit_a | Dace Flint | Recruit | life_recruit_dace | people.py |
| recruit_b | Wyn Ardent | Recruit | life_recruit_wyn | people.py |
| sailmaker | Ruth Canvas | Sailmaker | life_sailmaker | people.py |
| sawyer | Ulf Kerf | Sawyer | life_sawyer | people.py |
| ship_chandler | Morwen Cleat | Ship's Chandler | life_ship_chandler | people.py |
| stable_hand | Oswin Mane | Stable Hand | life_stable_hand | people.py |
| stall_cloth | Ida Bolt | Clothier | life_clothier | stage note |
| stall_flowers | Daisy Fenn | Flower Seller | life_herbalist | stage note |
| stall_gear | Tamsin Gimlet | Tinker | life_tinker | stall 1 |
| stall_honey | Meg Comb | Honey Seller | life_chandler | stage note |
| stall_produce | Nell Parsley | Greengrocer | life_grocer | stall 0 |
| tavern_keeper | Rolf Tankard | Tavern Keeper | life_tavern_keeper | people.py |
| warehouse_keeper | Dagny Tally | Warehouse Keeper | life_warehouse | people.py |
| watch_north | Warden Brisk | Night Watch | life_watch_brisk | people.py |
| watch_south | Sergeant Holt | Night Watch | life_watch_holt | people.py |

## Events

| id | actor | hours | note |
|---|---|---|---|
| dropped_crate | dockhand | 1000-11500 | a crate slips off the dock hand's shoulder; a player who lifts it (clicks it) gets his thanks and a few coins; nobody comes: he heaves it up himself |
| runaway_hen | chicken_keeper | 1000-11500 | a hen gets out of the coop and runs; a player who catches it (clicks it) brings it back; nobody does: it wanders home |
| catch_in | fishmonger | 22500-2500 | at first light the catch comes in: a call, fish on the tables, people come to look; a player who comes by gets a fish |
| street_song | shanty_busker | 6000-11500 | the busker strikes up a song; the people near come and stand round; a player who listened to the end and claps (clicks him) gets a share of the hat and an encore |
| crier_news | town_crier | 1000-11500 | the crier rings his bell and cries the island's real news: who came ashore today, how many are about, the weather, the hour |

## The nights

Where each NPC is at midnight: 75 asleep, 4 at the bar, 3 at work, 1 evening, 3 home, 6 seated, 9 service.

- mushroom_forager: at its post all night (its day keeps it there (stay))
- slag_poet: at its post all night (its day keeps it there (stay))

## Left out

- watch_south: post change lies beyond the routine's range, dropped
- citizen_scribe: post evening lies beyond the routine's range, dropped
- apprentice: post main: work saw has nothing to act on (needs workbench/logs/hull), dropped
- apprentice: post main: work hammer has nothing to act on (needs anvil/workbench/hull/table), dropped
- apprentice: post break: work eat has nothing to act on (needs seat/table/counter), dropped
- beekeeper: post main: work smoke_bees has nothing to act on (needs hive), dropped
- bench_cynic: post main: work read has nothing to act on (needs notice/shelf/desk/seat/table), dropped
- chicken_keeper: post main: work feed_hens has nothing to act on (needs hens), dropped
- chicken_keeper: post break: work eat has nothing to act on (needs seat/table/counter), dropped
- citizen_captain: post main: work spyglass has nothing to act on (needs view), dropped
- citizen_gardener: post main: work forage has nothing to act on (needs plants), dropped
- citizen_gardener: post sights: work spyglass has nothing to act on (needs view), dropped
- citizen_mason: post sights: work spyglass has nothing to act on (needs view), dropped
- citizen_widow: post break: work eat has nothing to act on (needs seat/table/counter), dropped
- crane_hand: post break: work eat has nothing to act on (needs seat/table/counter), dropped
- dock_scaler: post main: work gut_fish has nothing to act on (needs fishtable/table/counter), dropped
- egon: post main: work ledger has nothing to act on (needs desk/counter/table/crates/seat), dropped
- farmhand: post main: work feed_hens has nothing to act on (needs hens), dropped
- fisher: post main: work mend_net has nothing to act on (needs net/boat), dropped
- fisher: post work: work haul_net has nothing to act on (needs water/boat), dropped
- fishmonger: post main: work serve has nothing to act on (needs counter), dropped
- fishmonger: post main: work arrange has nothing to act on (needs counter/table/shelf), dropped
- fishmonger: post main: work gut_fish has nothing to act on (needs fishtable/table/counter), dropped
- fry_gossip: post main: work eat has nothing to act on (needs seat/table/counter), dropped
- gull_caulker: post main: work caulk has nothing to act on (needs hull/boat), dropped
- gull_gutter: post break: work eat has nothing to act on (needs seat/table/counter), dropped
- gull_netmender: post main: work haul_net has nothing to act on (needs water/boat), dropped
- gull_rower_a: post main: work haul_net has nothing to act on (needs water/boat), dropped
- gull_rower_b: post main: work haul_net has nothing to act on (needs water/boat), dropped
- harbourmaster: post main: work spyglass has nothing to act on (needs view), dropped
- hermit: post main: work read has nothing to act on (needs notice/shelf/desk/seat/table), dropped
- hermit: post main: work chop has nothing to act on (needs chop/logs), dropped
- hermit: post light_fire: work chop has nothing to act on (needs chop/logs), dropped
- lamp_lighter: post main: work polish has nothing to act on (needs counter/table/shelf), dropped
- lamplighter_town: post main: work light_lamp has nothing to act on (needs lamp), dropped
- landlady: post main: work sweep has nothing to act on (needs floor), dropped
- lark: post main: work feed_hens has nothing to act on (needs hens), dropped
- librarian: post main: work ledger has nothing to act on (needs desk/counter/table/crates/seat), dropped
- lighthouse_keeper: post main: work polish has nothing to act on (needs counter/table/shelf), dropped
- lost_tourist: post main: work read has nothing to act on (needs notice/shelf/desk/seat/table), dropped
- net_maker: post main: work haul_net has nothing to act on (needs water/boat), dropped
- quarry_broker: post main: work weigh has nothing to act on (needs scale/table/counter), dropped
- quarry_broker: post main: work count has nothing to act on (needs counter/table/desk/seat), dropped
- rivet: post main: work hammer has nothing to act on (needs anvil/workbench/hull/table), dropped
- rivet: post main: work saw has nothing to act on (needs workbench/logs/hull), dropped
- rook: post main: work read has nothing to act on (needs notice/shelf/desk/seat/table), dropped
- slag_poet: post main: work read has nothing to act on (needs notice/shelf/desk/seat/table), dropped
- stable_hand: post main: work sweep has nothing to act on (needs floor), dropped
- street_sweeper: post break: work eat has nothing to act on (needs seat/table/counter), dropped
- surveyor: post main: work ledger has nothing to act on (needs desk/counter/table/crates/seat), dropped
- watch_north: post main: work ring_bell has nothing to act on (needs sky), dropped
- watch_north: post watch2: work ring_bell has nothing to act on (needs sky), dropped
- watch_south: post watch1: work ring_bell has nothing to act on (needs sky), dropped
- bookie: post main: nobody to chat with at its hours, chat dropped
- citizen_gardener: post main: nobody to chat with at its hours, chat dropped
- citizen_widow: post main: nobody to chat with at its hours, chat dropped
- fry_gossip: post main: nobody to chat with at its hours, chat dropped
- fry_gossip: post work: nobody to chat with at its hours, chat dropped
- gate_guard: post main: nobody to chat with at its hours, chat dropped
- keep_baker: post break: nobody to chat with at its hours, chat dropped
