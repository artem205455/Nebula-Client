# brand/

`logo.png` is the product's mark, taken byte for byte from
`Nebula-Launcher/cpp/design/logo.png`, the launcher's own 1024 × 1024 design
asset. `logo.svg` is a vector of the same geometry — one triangular N with a lit
face and a shaded face — so the mark can be compared with the port in
`com.nebula.client.rendering.BrandMark`, which draws those three polygons.

The previous mark is kept as `logo.svg.backup`, and the installer keeps its
previous PNG as `frontend/dist/logo.png.backup`; nothing was deleted.

Equal-area triangles in a 1024 view box:

| Polygon | Points |
| --- | --- |
| lit right face | (512, 56) (952, 968) (676, 968) (512, 616) |
| shaded left face | (512, 56) (512, 616) (348, 968) (72, 968) |
| crossbar | (348, 968) (512, 616) (676, 968) (512, 928) |

If the mark changes, both files change together and `BrandMark` is updated to
match — not the other way round.
