# Gym glossary

**Workout**: A named plan Eric follows, made of Days. The main one is the 3-day full-body routine. The sessions at the office are a separate Workout (Lower / Upper), not part of the main one. The main Workout aims for 3 Sessions a week; the Office Workout has no weekly schedule, and its Days are done whenever.

**Day**: One of a Workout's days (Day 1, 2, 3 in the main Workout; Lower, Upper in the Office Workout). It is made of Supersets in order.

**Superset**: Two Exercises, A and B, done alternately with rest between them. Its number (1–4) is its place in the Day. The two are chosen to work different muscles on equipment close together, so a Superset is never split up. When equipment is busy, Eric does a different Superset first and comes back.

**Exercise**: One movement in a Superset, such as "Lat pulldowns", with its own set count and rep range.

**Swap**: Doing B before A inside a Superset during one Session. The routine itself doesn't change. In the app there is no Swap button: whichever Exercise Eric sets up first goes first. (Not the cooking glossary's Swap, which means a substitute ingredient.)

**Session**: One visit to the gym where Eric does one Day of a Workout.

**Set**: One round of an Exercise, recorded as weight × reps.

**Location**: Where a Session happens (gym or office). Machine settings, like seat height, belong to an Exercise *at* a Location.

**Call**: Eric's decision, after an Exercise, about what to do next time: Up, with the weight to start at next time. No Call means repeat the same weight. Only Eric sets it; the app doesn't suggest one.

**Up**: A Call that the next Session must increase the weight on that Exercise, however Eric feels. The app suggests it only when every set reached the top of the rep range.

**Could up**: An older Call, found only in imported history: the next Session may increase if Eric feels good. The app no longer offers it.


**Default routine**: The routine the app is built with and loads on first install, kept in the repo. After that, the routine on the phone is the master.

**Routine update**: A new routine offered to the app from outside it, by a Claude session. The app shows what's changing, and it only replaces the current routine when Eric accepts it.

**Export**: A file of everything in the app (routine, Sessions, Sets, Calls), written after each Session so a copy can reach the repo or a Claude chat.

**Alternative**: Another Exercise listed on an Exercise as a ready choice to do instead of it for one Session, for any reason (busy equipment, Location, how he feels). Eric can also pick any other Exercise instead, listed or not. Whatever he does keeps its own history and Calls, and the main Exercise stays the default.

**Exercise note**: A note Eric keeps on an Exercise that shows every time it comes up, unlike a note on one Session.

**Setup**: How to arrange the equipment before an Exercise's first set (pulley height, attachment, bench angle, bar height, band). It applies at any Location; the numbers for one Location's machines are its settings.
