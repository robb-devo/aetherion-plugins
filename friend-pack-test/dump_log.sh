#!/bin/bash
# prints the interesting parts of a run's game log into the job log (artifacts cannot be read from outside GitHub)
for D in "$@"; do
  L="$D/game.log"; [ -f "$L" ] || continue
  echo "::group::$D: errors and exceptions with context"
  grep -nE -B3 -A22 "Caught exception|Exception in|\[autoshots\] step .* failed|Failed to|Could not|quickPlay|Quick" "$L" | cut -c1-300 | head -260
  echo "::endgroup::"
  echo "::group::$D: autoshots lines"
  grep -E "\[autoshots\]" "$L" | cut -c1-260 | head -120
  echo "::endgroup::"
  echo "::group::$D: last 60 lines"
  tail -60 "$L" | cut -c1-260
  echo "::endgroup::"
  echo "::group::$D: launch arguments"
  grep -E "Program Arguments|--quickPlay|Launched|Setting user|Backend library|OpenGL|Connecting to" "$L" | cut -c1-260 | head -20
  echo "::endgroup::"
done
