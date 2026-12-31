# Named rigid scene boxes: approved integration slice

## Authority and scope

Parent approved extending the canonical WorkcellState. The independent object API is generic: named box, pose and half sizes. No program replay, automatic creation on unknown names, guessed Tool2 calibration, duplicate SchoolGripper, or separate scene pose cache.

Original source was read only at C:/EpsonRC70/projects/roboticsClass/PruebaEmotions/Main.prg. It sets Pizarron half sizes 198.5,147.5,1.5 and uses Robot.Pick with Tool2. Place on an already released board is caught as error7779 by the program.

Installed SimSet_Statement.htm documents PositionXYZ in [-100000,100000]mm, RotationXYZ in [-360,360]degrees and HalfSizeXYZ in [0.001,100000]mm. Error_Codes_7000_to_7999.htm identifies 7776 unknown object, 7778 already registered part, 7779 not a part and 7780 unknown tool.

## API and canonical representation

- NamedRigidBox(name, pose, halfSize) is a validated construction/projection DTO.
- SceneBoxProperty addresses the nine documented numeric properties.
- SceneBoxRuntime create/get/set operates on WorkcellState entities. Render dimensions and collision half extents derive from the same values.
- WorkcellState.sceneAttachments holds explicit SceneRigidAttachment records, separate from automatic gripper attachments. A named box has a marker/name on its canonical WorkcellEntity, not a second pose map.
- Pick requires a known tool number and valid rigid flange/tool transforms. It captures flangeToTool and toolToObject without changing world pose. Future flange motion applies flangeNow * capturedTool * relative. Changing the selected TCP does not teleport an already rigidly attached object.
- Place first follows to the current flange pose and removes the explicit attachment. Unknown/unattached/already attached cases fail explicitly.
- Attached objects cannot be directly resized/repositioned by the initial API; release first. Explicit simulator Pick is registration, so no undocumented proximity rule is invented.

## Runtime and collision integration

SharedRuntime commands perform canonical mutations. Scene property setters are explicit instantaneous edits, checked for destination collisions; they are not interpolated robot motion. Robot motion with a held box continues through the existing swept collision guard. Collision geometry must include loose board versus robot/tool and held board versus fixtures/robot. No blanket board collision exemption is permitted.

Explicit attachments follow the flange even if no functional tool is currently selected. Existing automatic gripper output behavior must not detach an explicitly picked board. Existing render consumers obtain the new boxes from WorkcellGeometry without a second rendering source.

## Validation sequence

1. Observe missing-API RED for the staged SceneBoxRuntimeTest after the root math build releases the lane.
2. Implement property/shape consistency, immutable state changes, explicit attachment transforms and bounds.
3. Verify rotated pick/follow/place, tool availability and published error codes.
4. Add runtime tests for guarded destination rejection, actual motion following and swept collision with a carried object.
5. Run focused then full regression through the coordinated single Gradle lane.

Scene object and attachment persistence is not implemented by the current project session codec. This slice must not claim that scene state survives process recreation; persistence needs an explicit later codec extension. Source SimGet/SimSet compiler binding and Emotions main acceptance remain separate work.
