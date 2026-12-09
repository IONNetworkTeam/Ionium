package org.taumc.celeritas.impl.render.text;

//? if >=1.8 {
/*/^* Implemented by the text renderer through a mixin, so platform-specific mixins can reach its batch. ^/
public interface GlyphBatchHolder {
    GlyphBatch celeritas$getGlyphBatch();

    TextVboCache celeritas$getTextCache();
}
*///?}
