# Shared document actions

The owner requested four matching controls wherever a document is presented. Receipt and statement mockups now show this revision. Apply the same pattern to other document previews when implementing them.

Use one horizontal row of four equal mint buttons with forest outline icons. Keep the action order, icon shapes, size, stroke, spacing and accessible names consistent. Omit visible text labels. Each target must be at least 48 dp; keep all four controls on one line at the reference phone width.

| Order | Action | Shared icon | Spanish accessible name | English accessible name |
| --- | --- | --- | --- | --- |
| 1 | Share | Three connected nodes | Compartir | Share |
| 2 | Print | Printer with paper | Imprimir | Print |
| 3 | Download | Down arrow into a tray | Descargar | Download |
| 4 | Open | Square with an arrow pointing out toward the upper right | Abrir | Open |

Use the same localized resource for each action across document surfaces. Preserve accessible names and show those same names in tooltips for long press, pointer hover or keyboard focus. Keyboard and accessibility traversal follow the visual order. The final app must support all seven languages without putting text back into only one document's toolbar.

All four actions operate on the document currently shown. Share hands it to the system share flow; Print uses system printing; Download uses explicit document saving; Open hands it to an external viewer. Statements use their original bank PDF bytes. Receipts use the existing generated receipt document and preserve their outcome qualification. These actions must not submit banking operations or alter document contents.

This is a design contract for future implementation. The raster buttons in the gallery are illustrative. The revised PNGs and exact edit prompts are recorded in document-actions-revision.json and prompts.json. Original approved images remain available as 05-receipt.png and 06-statements.png.
