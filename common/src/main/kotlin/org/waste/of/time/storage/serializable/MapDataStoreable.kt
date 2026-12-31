package org.waste.of.time.storage.serializable

import net.minecraft.world.level.saveddata.maps.MapItemSavedData
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtUtils
import net.minecraft.nbt.NbtIo
import net.minecraft.network.chat.MutableComponent
import net.minecraft.world.level.storage.LevelResource
import net.minecraft.world.level.storage.LevelStorageSource
import org.waste.of.time.WorldTools
import org.waste.of.time.WorldTools.LOG
import org.waste.of.time.WorldTools.config
import org.waste.of.time.WorldTools.mc
import org.waste.of.time.manager.CaptureManager
import org.waste.of.time.manager.MessageManager
import org.waste.of.time.storage.CustomRegionBasedStorage
import org.waste.of.time.storage.Storeable
import org.waste.of.time.storage.cache.HotCache
import net.minecraft.util.FileUtil

class MapDataStoreable : Storeable() {
    override fun shouldStore() = config.general.capture.maps
    override val verboseInfo: MutableComponent
        get() = MessageManager.translateHighlight(
            "worldtools.capture.saved.mapData",
            CaptureManager.currentLevelName
        )
    override val anonymizedInfo: MutableComponent
        get() = verboseInfo

    override fun store(
        session: LevelStorageSource.LevelStorageAccess,
        cachedStorages: MutableMap<String, CustomRegionBasedStorage>
    ) {
        val dataDirectory = session.getLevelPath(LevelResource.DATA)

        mc.level?.let { world ->
            // this map doesn't seem to be cleared until the world closes
            world.allMapData.filter { (component, _) ->
                HotCache.mapIDs.contains(component.id)
            }.forEach { (component, mapState) ->
                val id = component.id
                CompoundTag().apply {
                    store("data", MapItemSavedData.CODEC, mapState)
                    NbtUtils.addCurrentDataVersion(this)
                    // Since 26.1 maps are stored in data/minecraft/maps/
                    val mapFile = MapItemSavedData.type(component).id()
                        .withSuffix(WorldTools.DAT_EXTENSION)
                        .resolveAgainst(dataDirectory)
                    FileUtil.createDirectoriesSafe(mapFile.parent)
                    NbtIo.writeCompressed(this, mapFile)
                    if (config.debug.logSavedMaps) {
                        LOG.info("Map data saved: $id")
                    }
                }
            }
        }
    }
}
