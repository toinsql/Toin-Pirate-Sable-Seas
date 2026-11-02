# Capstan player animation source

Open `capstan_player_bedrock.bbmodel` in Blockbench and switch to **Animate**. The skeleton is organized around these bones: `torso`, `head`, `leftArm`, `rightArm`, `leftLeg`, `rightLeg`.

- `capstan_hold`: standing grip pose.
- `capstan_push`: repeating push and foot cycle.

Select an animation in the left panel, then select a bone in the outliner and edit its rotation keyframes in the timeline. Keep the bone names intact; the game animation targets those body parts. The current game runtime still applies the pose procedurally in `CapstanPlayerAnimation.java`; Blockbench edits are an authoring source and are not hot-loaded into the game yet.


