# Silk keyboard • interaction decisions

## Precision revision

- Hold Space for about half a second, then slide horizontally or vertically and lift. For selection, open Edit text, turn on Select and use the arrows or pad. Cursor gestures and bounded hold delete are optional. Sliding away stops deletion. Backspace recovery still takes priority for a pending correction.
- Under Keyboard size try a personalized layout. The same comparison is available in the profile and after calibration. Compare two fictional lines and keep the original or explicitly save the adjusted height, lift, letter size and visual gap. This choice never saves a new touch profile.
- Tools → Layout holds number row, docking, floating, capitalization for editors requesting it, long-press choices and case display. Drag the floating header to move it. Tools → Appearance has seven themes, spacing and legend size. Feedback controls vibration, sound, previews and Space gestures.
- Hold a vowel, period, comma or rupee key, lift, then tap a character. Emoji search is local. Tools → More tools offers a pinned shortcut, clipboard actions, languages, offline voice, a phrasebook and three original GIFs. Language panels are literal. Glide and single-stroke letter entry require candidate confirmation. Ordinary typing has no suggestion strip. Voice requires a user-granted microphone permission, compatible on-device recognition and explicit insertion.
- See [actual validation](06-status.md) and [privacy](04-privacy.md). The following earlier design notes describe the baseline and proposals at that time.

## Original local debug build

The keyboard is the main product surface. Keep typing, moving the cursor, switching keyboards, privacy and recovery within reach. Keep an ordinary tap immediate. A user should be able to resize the keyboard without understanding a unit of measurement.

- The four-square button opens tools. The top-right button opens resizing directly in ordinary fields. Home → Keyboard size offers the same editor before enabling the keyboard.
- Drag the top edge to grow or shrink. The bottom edge moves the lower boundary, leaving room below. With no room below, pull that edge up first. Drag the center to move the whole keyboard vertically. The horizontal layout stays fixed.
- Tapping the top edge grows the rows. Tapping the bottom edge shrinks them. Tapping the center raises the board. The accessibility actions include the reverse operations. Reset previews the default, Done saves and Back or × cancels. The limits reserve space for the editor. Compact windows keep a separate fit.
- Appearance offers Dusk, Peach and Day, plus letter sizing. Feedback controls key previews, vibration, Space swiping and reduced motion. The edit panel offers arrows, Select all, Copy and Paste via editor actions. An app may decline a command. No clipboard history is captured.
- Tap Shift twice within 380 ms to lock capitals. Tap once more to release. The letter faces match the capital styling of the reference. Shift changes the icon, fill and accessible output. Space swiping requires 26 dp horizontal travel and twice as much horizontal as vertical travel before activation. The 16 dp step and initial threshold need human trials. Plain Space still uses the decoder.
- Private and sensitive fields keep their bypass. The switch button remains available. No suggestion strip, clipboard polling, network or new permissions.

## Why these choices

[Gboard's resize interaction](https://9to5google.com/2023/08/02/gboard-resize-android/) puts size and position on the object being adjusted. [Google's keyboard help](https://support.google.com/gboard/answer/2842292?co=GENIE.Platform%3DAndroid&hl=en) describes horizontal Space swiping. [Google's editing tools](https://blog.google/products-and-platforms/products/search/gboard-android-gets-new-languages-and-tools/) offer another way to make precise edits. These are public behavior references. The local design keeps a tap alternative to dragging, and reserves the center of the toolbar for recovery. The Silk handoff informed the key faces, preview motion, accent buttons and tool grid. The resize interaction supersedes its slider.

## Original experiment list

1. **Try the fit before saving.** Add a private two-line trial inside the app's size editor. Let someone switch between the old fit and draft, then keep either. Measure repeated repairs and comfort on two unseen fictional lines. Never replace a profile just because the layout changed.
2. **Make accidental changes easy to reverse.** Give Undo and Restore distinct filled buttons in the same place, with optional tactile feedback. Test a deliberate double after a filtered tap and an unintended correction followed by a cursor move. Stale recovery must disappear. Do not let concurrent corrections move the surrounding controls.
3. **Faster punctuation and numbers.** Offer an optional number row above the alphabet. A hold on period could open a persistent punctuation palette with an explicit tap to confirm. Avoid auto-selecting on shaky releases. Add accented letters and match Enter to Search, Send, Next and multiline editors. Preserve the full alphabet grid and verify symbol pages in passwords.
4. **Reach and comfort.** Test left and right docking with a large swap-side button. Separate reach settings from learned aim offsets. Offer a layout only if it helps the person during a trial. Keep the layout stationary during ordinary typing. Compare high-contrast legends and visible case changes against static capital faces.
5. **Custom tools.** Let the user pin one favorite action in the toolbar, with tap-to-replace as an alternative to reordering by drag. Keep resize, privacy and recovery fixed. Add local emoji categories and search before GIFs or network features.
6. **Separate input modes.** Multilingual layouts, glide typing, handwriting and voice each need their own evaluation. Start with the languages and grip patterns people actually use. Never interpret a wobbly tap sequence as a glide unless that mode has been selected. Evaluate microphone access and offline availability before promising dictation.

## What to measure

Compare the old and new keyboards in counterbalanced order. Ask people to find Resize, move it, undo a spelling change, preserve a deliberate double and edit a letter without tapping the message. Record completion without hints, unintended cursor moves per 100 spaces, accidental mode switches, recovery success, and the preferred layout. Collect no editor contents. Test TalkBack, switch access, large fonts and animation disabled. Validate normal and compact windows, gesture navigation and three-button navigation on physical devices.
