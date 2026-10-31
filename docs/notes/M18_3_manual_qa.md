# M18.3 - Shore foam manual QA

Not yet executed. The shore-foam contribution uses the near ring, cached coastal distance/direction, stable shoreline variation and the existing foam buffers. The near ring requires all four corners to be water for textured foam; coarser rings are deliberately excluded from the new contribution because their quads can span dry land between sampled corners.

- [ ] On a straight, connected low shore, observe foam forming as successive coastal crests disappear at 20 blocks; confirm it moves towards land.
- [ ] Track several patches: some should reach the water's edge, while others fade smoothly at varied distances. Repeat to check that variation is bounded and stable rather than flickering.
- [ ] Follow foam around a curved shore, a concave bay, an island and opposing shores. Confirm its direction follows the local shoreline throughout, without crossing intervening land or jumping at cell/chunk boundaries.
- [ ] Check a three-block-high bank and a continuous four-block-high wall at sea level. Only the low shore should generate foam from the 20-block disappearance rule.
- [ ] Inspect shore contact from above and from a low angle. Foam must remain on loaded water, not hover over dry blocks, roofs, partial obstructions or missing chunks.
- [ ] Edit terrain, load/unload neighboring chunks, teleport and reconnect. Confirm old foam does not persist on changed land and unavailable coastal data fades safely.
- [ ] Compare calm ocean, shallows and enclosed water; confirm M1/M12 behavior and ambient M14 whitecaps remain coherent. Check textured and Iris fallback paths, near/mid/far rings and underwater views.
- [ ] Profile allocations and frame time with a complex shoreline and multiple simultaneous patches. Confirm the new path has bounded storage and no per-vertex allocations or terrain scans.

Inspection: `FoamField.advectAndMix` currently uses one wind/current vector at the grid center, so it does not follow irregular shore normals. `OceanRenderer` multiplies ordinary foam by the M1 wave factor and exits the quad path when all combined wave activity is zero; both can suppress a shore-foam layer inside 20 blocks. A future implementation must sample the existing server-synchronized coastal field outside vertex loops, retain per-patch or per-cell variation, clip to confirmed water, and give shore foam its own emission/culling path without changing wave-height parity.
