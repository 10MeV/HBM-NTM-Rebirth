# Waterfall Plumes for Forge 1.20.1

Copyright Waterfall contributors, including Nertea, Zorg, KnightofStJohn and Nessus.
Original project <https://github.com/KSPModStewards/Waterfall>, tag 0.11.0,
commit 6be4f897ad86577c6ce2c17e6da0848b14d5250a. See the preserved upstream
README, license and template header credits in 0.11.0-6be4f897/.

The renderer, converted assets and shaders adapted from the supplied text
mod are licensed under [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/).
Preserve attribution, indicate changes and keep adaptations under the same terms.
No commercial distribution. These covered portions retain their own license within the HBM distribution.

The text mod adapted Waterfall models, shaders, materials and curves to Forge,
GLSL and JSON. Its implementation drew on Wildfires for coordinate conversion,
interpolation, time scaling, material seeds, framebuffer depth and blending.
This version exposes model-space nozzles independent of engine blocks, separates
effect submission from drawing, shares the caller's depth pass, caches parsed
effects and skinning work, and attenuates distortion behind transparency.
The original evidence and conversion notes for text are preserved unchanged.
Java sources are included in META-INF/third_party_licenses/waterfall/sources. The adapted GLSL and JSON are
the runtime sources in assets/waterfall_plumes.

The renderer is now compiled into HBM’s main source set. Its client event subscriptions use the HBM mod id. The waterfall_plumes resource namespace, rendering algorithms and original source notices are retained.
