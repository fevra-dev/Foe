# Lessons

Newest first, in plain English. Terms marked with * are in the glossary at the bottom.

## 1. Fixing one monster at a time kept breaking others (2026-12-24)

**What happened.** Foe draws a small portrait of each monster and has to guess where the head is. Every guess is a rule
that applies to all of them: "start at the top of the body", "ignore see-through parts", "a wide body is mostly head".
Earlier rounds changed a rule to fix the monsters someone had noticed, checked those, and moved on. The next look in
game then found different monsters broken.

**Why it was dangerous.** Nothing failed. The tests passed, because each one checks a small made-up shape, and the
monsters being looked at really were better. The damage was in monsters nobody was looking at.

One example from this branch: the Spiritual mages were framed from the shoulders, because their hoods are see-through
and see-through parts were ignored. The first fix counted see-through parts when there were only a few. It fixed the
mages, and it put the smoke above the fire giants in the frame instead of their faces. The second fix asks whether the
solid part has a head of its own. It got both right, and set back Commander Zilyana and the Drakes.

**What ended the guessing.** One run in game saved the shapes of 1,988 monsters to disk. Now one command redraws all of
them in a minute or two, without the game:

    ./gradlew galleryOffline --args="build/foe-gallery build/foe-gallery-offline"

After each rule change we redrew everything into a new folder, listed the pictures that had changed, and looked at those
beside the old ones. This does the listing and draws them side by side:

    uv run --with pillow python docs/research/portrait-framing/compare.py OLD_FOLDER NEW_FOLDER changed.png

Zilyana and the Drakes are still wrong, but we know it, and they are on a list in
`docs/superpowers/specs/2026-10-15-portrait-framing-design.md`.

**What to do next time.**

1. When a rule applies to many things, save all the real inputs first and make re-running them cheap. Then tune.
2. After each change, look at everything that changed, not only at what you meant to fix.
3. Keep a short list of cases that were already good, and check it every time. That is how the bats were caught.
4. Keep the small tests too. They say why a rule exists; the corpus* shows what it does to everyone else.
5. Write down what is still wrong, by id, so the next person does not find it again from nothing.

## Glossary

- **Corpus:** the full collection of real inputs, here the saved shapes of 1,988 monsters.
