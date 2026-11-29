---
id: 07
title: Check the unknowns on Eric's phone
parent: map
labels: [wayfinder:task]
status: closed
assignee: claude
blocked_by: [02]
---

## Question

These answers decide how workout mode keeps the timer cueing with the screen locked, which app Eric should use, and which sound it plays.

Eric doesn't need the screen kept on. He needs the timer to keep going with the screen locked and still cue him at 1:30 left and at 0:00.

Find out on Eric's Android phone, in both the Claude Android app and Chrome:
1. **Locked-screen cues:** with the screen locked for a full 2:00 rest, are both cues heard on time? Try each way of keeping the page running and record which works:
   - (a) a beep scheduled ahead on the Web Audio clock;
   - (b) (a), plus a near-silent audio loop that keeps the page playing media in the background;
   - (c) an HTML `<audio>` element started with the countdown.
2. **Saving:** is `claude.use("db")` non-null, and does a write made on the phone show up on desktop?
3. **Sound:** which of 3–4 gentle sounds, synthesised in Web Audio so no sound files are needed, does Eric prefer? Candidates:
   - a soft marimba note;
   - a two-tone chime;
   - a low bell;
   - a short wooden "tok".

   Each comes in two versions: one strike for the 1:30 cue (first Exercise) and two strikes for the 0:00 cue (second Exercise). The aim is noticeable through earbuds or a pocket, but not jarring.

**Agent (AFK):** build a tiny private test page that:
- has a Start button (which also unlocks audio);
- shows a countdown that is based on the end time, so it stays correct after unlocking;
- offers the three ways of keeping the page running;
- has a pass/fail checklist for saving;
- has a sound picker with preview buttons.

**Eric (HITL):** run it in both places, ideally at the gym, and report which way worked, whether saving works, and which sound he likes.

## Progress

- **Agent part done (2026-11-29):** the test page is the private artifact [Gym Phone Check](https://claude.ai/artifact/1MLKY144k7EFijqrrngJUM).
  - Results save to its `db`: `results/<place>` (place is `claude-app`, `chrome` or `desktop`) and `pings/<place>`. Read them with ArtifactData to resolve this ticket.
  - For each locked run the page also records on its own whether the audio clock (a, b) or the track (c) kept moving while the screen was locked.
- **Waiting on Eric:** run (a), (b) and (c) in the Claude app and in Chrome, run the save test on the phone, open the page on desktop, and pick a sound.
- **First results (2026-11-29), Claude app only:**
  - Saving works: `db` and the user id are available, the private save reads back, and the shared save went through.
  - Way (a), quick 0:20 try: both cues were missed, and the audio clock paused while the screen was locked.
  - Nothing saved yet for (b), (c), Chrome, the desktop check or the sound pick.
- **Added from Eric:** the lock screen should show the time to go. Version 2 of the page sets the lock-screen media player's title to "m:ss to go" during way (c) and asks whether it showed.
- **Second round (2026-11-29), Claude app:**
  - Way (a), quick try: the audio clock kept running for 39 s locked. The 1:30 cue was heard on time; the 0:00 cue was not. The page had been stopping all sound right at 0:00, which may have cut off the last cue.
  - Eric saw no time to go on the lock screen. No (c) run was saved, and the Claude app's built-in browser may not pass media info to the lock screen at all.
  - Eric doesn't love the four sounds and wants them a little longer.
  - **New constraint:** Eric listens to YouTube Music while training, so the timer has to work alongside it.
- **Page version 3:**
  - Five longer, softer sounds: singing bowl, kalimba run, vibraphone, warm swell and soft harp.
  - The last cue now gets 6 s to ring out.
  - Each locked run's automatic result saves even without tapping Save.
  - Every run asks what YouTube Music did: kept playing, got quieter, paused, or wasn't on.
- **Risk to check:** a page playing its own audio track, as (c) does, may pause YouTube Music and take over the lock-screen player. If it does, the lock-screen countdown and Eric's music can't both work from an artifact.
- **Third round (2026-11-29), Claude app:**
  - Eric can't hear the cues over YouTube Music, and they're a little quiet. He wants each cue to ring at least twice.
  - The page still stops running once the screen is locked, and there's no time to go on the lock screen.
  - Picked sound so far: kalimba run.
- **Page version 5:**
  - Cues are boosted and compressed, with volume defaulting to full.
  - The first cue now rings twice and the second three times.
  - New way (d): a near-silent Web Audio hiss keeps the page awake, and each cue plays as a short `<audio>` clip under 5 s. Chrome on Android should give short clips "duck" audio focus, so YouTube Music dips instead of pausing. This is unverified.
- **Emerging conclusion:**
  - The lock-screen countdown needs the page to own the phone's media player, which would push YouTube Music off it. A web page can't have both.
  - The Claude app looks unable to keep a page running while the screen is locked. Chrome is the remaining hope.
  - If Chrome fails too, the options are keeping the screen on while dimmed, or deciding the installable web app is in scope after all.

## Resolution

On Eric's Android phone, a claude.ai artifact can't cue him through a rest with the screen locked while YouTube Music plays. There's no app or method that works.

1. **Locked-screen cues:**
   - **Claude app:** the page stalls once the screen locks. The audio clock paused in two of three runs, the 0:00 cue was missed in the third, and Eric reports nothing plays once locked.
   - **Chrome:**
     - Way (d) kept its near-silent audio going for 13 s locked, yet no cue played. The page's own timer stops firing while the screen is locked, even with audio running.
     - The short cue clip didn't make YouTube Music dip.
   - **Lock screen:** no time to go appeared in either app. Showing it would need the page to take over the phone's music player, which conflicts with YouTube Music anyway.
2. **Saving works.**
   - In the Claude app: `db` and the user id were available, and the private save read back.
   - Writes from the Claude app and from Chrome on the phone were both read back from desktop through ArtifactData.
3. **Sound:**
   - Eric picked the kalimba run.
   - He wants cues to ring at least twice and to be loud enough to hear over music.
   - The original four sounds were too short and too quiet.

**What this means:** the locked-screen behaviour agreed in the map's timer notes can't be met by an artifact. Eric has to choose between keeping the screen on during workout mode (in scope) and a native Android app (out of scope today).

Test page: [Gym Phone Check](https://claude.ai/artifact/1MLKY144k7EFijqrrngJUM), version 5. Results are in its `results/` collection.
