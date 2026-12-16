# Fishing minigame v2 (agreed, not built)

Robb said yes to this design on 2026-12-16 ("klingt wesentlich besser"). Build it **after the new main island**, in a
thread of its own. It replaces the tug in `DESIGN.md` ("The minigame"); everything not named here stays.

## Why

Robb played the live version (survival, isle lesson) and did not understand it:

- The nibble lights up like a bite but asks for nothing.
- The heavy fish has to be followed with the camera. The label says so only once the grip already drains, and a click
  during the tug loses the fish.
- "Circling" reads like a task. It stands in three places: the approach of every cast (`FishingHud.approachLabel`), the
  lesson stage FIND (`LakeLesson.paint`, `onMiss`) and the 40 s second chance (`TheLine.waitTag`, `missed`).
- The lesson forces the same rare fish again after every loss, and its hint ("watch the narrow green") is wrong for a tug.

Measured with a test player on the harbour basin (rare fish, plain rod, 4 casts each): following about 0.35 s behind the
fish wins 4 of 4; 0.75 s behind, doing nothing, or clicking during the tug wins 0 of 4.

Robb's rules for the new one: no frantic looking left and right, players skip every dialogue, so it must be learnable
without text and without frustration.

## The design

1. **No more tug.** A heavy fish uses the same track and the same button as every fish: rare = 3 hits on green,
   legendary = 5. Each hit pulls the fish visibly closer. A click off the green lets it run back a piece; only after
   several is it gone.
2. **The first bites teach it.** On a player's first bite ever the fish stands still on green until they click. The
   second is slow, from the third on the pace is normal. No text needed.
3. **Quiet nibble.** The float only dips a little: no label, no light in the focus element. A click during a nibble costs
   nothing. The real bite is the only loud moment.
4. **"Circling" goes** from all three places. The lesson's heavy-fish stage shows "Heavy fish: 3x green" with a counter.
   After two losses the green gets wider, so nobody is stuck in the lesson.

## Open, to settle while building

- How many clicks off the green lose a heavy fish (the proposal only says "several"), and the pace per hit.
- Whether the "first bites" count is per player for good (it has to survive a server change and a wipe).
- Whether a cancelled reel (`CAUGHT_FISH`) leaves the float out: every hit but the last needs that. Not tested yet.
- A reel during a nibble is a plain `REEL_IN` today and takes the float in; "costs nothing" needs an answer for that.
- The lesson's texts (Maren) still say "same bar as the harbour", as if the player had learned it there. The lesson does
  not run in creative at all. Robb also wants the entry into Fishing and the isle looked at again.

## Where it lives

`FishingController` (phases, `fightTick`, `miss`, `nibbleTrap`), `CastSession`, `Fight` (goes), `Minigame` and
`minigame.*` in `config.yml`, `FishingHud`, `isle/TheLine`, `isle/LakeLesson`; tests in `MinigameTest`.
Live configs keep existing values, so changed `minigame.*` numbers need a config patch in the round.
