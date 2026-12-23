#!/bin/bash
# Places one fake call on a running Android emulator and reports RANG or BLOCKED.
# Usage: emulator-call.sh NUMBER [LABEL]
A=${ADB:-adb}; n=$1
idle(){ for i in $(seq 1 25); do $A shell dumpsys telecom 2>/dev/null | sed -n '/mCalls:/,/mPendingCalls/p' | grep -q '\[Call id=TC' || return 0; sleep 1; done; echo "NOT IDLE"; }
idle; sleep 3; $A logcat -c; $A emu gsm call "$n" >/dev/null
r=nothing; for i in $(seq 1 25); do L=$($A logcat -d -s Telecom:*); id=$(echo "$L" | grep FILTERING_INITIATED | tail -1 | grep -o 'TC@[0-9]*'); M=$(echo "$L" | grep "${id:-XX}:"); echo "$M" | grep -q 'START_RINGER' && { r=RANG; break; }; echo "$M" | grep -q SET_DISCONNECTED && { r=BLOCKED; break; }; sleep 0.7; done
printf '%-13s %-7s %-6s %-34s %s\n' "$n" $r "$id" "$(echo "$M" | grep -oE 'SCREENING_COMPLETED, \[[A-Za-z]+' | head -1)" "$2"
$A emu gsm cancel "$n" >/dev/null 2>&1
