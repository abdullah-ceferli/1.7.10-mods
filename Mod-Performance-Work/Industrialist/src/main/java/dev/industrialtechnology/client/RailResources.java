package dev.industrialtechnology.client;
import net.minecraft.client.resources.*;
public final class RailResources implements IResourceManagerReloadListener {
    public void onResourceManagerReload(IResourceManager manager) {
        ImportedRailMesh.clear();
        TrackRenderer.clear();
    }
}
