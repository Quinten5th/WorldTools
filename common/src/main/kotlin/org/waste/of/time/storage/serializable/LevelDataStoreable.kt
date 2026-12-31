package org.waste.of.time.storage.serializable

import net.minecraft.core.UUIDUtil
import net.minecraft.nbt.*
import net.minecraft.network.chat.MutableComponent
import net.minecraft.util.Util
import net.minecraft.world.level.LevelSettings
import net.minecraft.world.level.gamerules.GameRuleMap
import net.minecraft.world.level.gamerules.GameRules
import net.minecraft.world.level.storage.LevelData
import net.minecraft.world.level.storage.LevelResource
import net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess
import net.minecraft.world.level.storage.PrimaryLevelData
import org.waste.of.time.Utils.toByte
import org.waste.of.time.WorldTools.DAT_EXTENSION
import org.waste.of.time.WorldTools.LOG
import org.waste.of.time.WorldTools.config
import org.waste.of.time.WorldTools.mc
import org.waste.of.time.config.WorldToolsConfig.World.WorldGenerator.GeneratorType
import org.waste.of.time.manager.CaptureManager
import org.waste.of.time.manager.CaptureManager.currentLevelName
import org.waste.of.time.manager.MessageManager
import org.waste.of.time.manager.MessageManager.translateHighlight
import org.waste.of.time.storage.CustomRegionBasedStorage
import org.waste.of.time.storage.Storeable
import java.io.File
import java.io.IOException

class LevelDataStoreable : Storeable() {
    override fun shouldStore() = config.general.capture.levelData

    override val verboseInfo: MutableComponent
        get() = translateHighlight(
            "worldtools.capture.saved.levelData",
            currentLevelName,
            "level${DAT_EXTENSION}"
        )

    override val anonymizedInfo: MutableComponent
        get() = verboseInfo

    /**
     * Since 26.1 most of what used to live in level.dat (world gen settings, game rules, weather, ...)
     * is stored as separate saved data files in data/minecraft/. The singleplayer player is no longer
     * embedded either: it is referenced by singleplayer_uuid and loaded from players/data.
     *
     * See [net.minecraft.world.level.storage.PrimaryLevelData.parse]
     */
    override fun store(
        session: LevelStorageAccess,
        cachedStorages: MutableMap<String, CustomRegionBasedStorage>
    ) {
        val resultingFile = session.getLevelPath(LevelResource.ROOT).toFile()
        val dataNbt = serializeLevelData()
        // if we save an empty level.dat, clients will crash when opening the SP worlds screen
        if (dataNbt.isEmpty) throw RuntimeException("Failed to serialize level data")
        val levelNbt = CompoundTag().apply {
            put("Data", dataNbt)
        }

        try {
            val newFile = File.createTempFile("level", DAT_EXTENSION, resultingFile).toPath()
            NbtIo.writeCompressed(levelNbt, newFile)
            val backup = session.getLevelPath(LevelResource.OLD_LEVEL_DATA_FILE)
            val current = session.getLevelPath(LevelResource.LEVEL_DATA_FILE)
            Util.safeReplaceFile(current, newFile, backup)

            writeSavedData(session, "world_gen_settings", generatorMockNbt())
            writeSavedData(session, "game_rules", serializeGameRules())
            LOG.info("Saved level data.")
        } catch (exception: IOException) {
            MessageManager.sendError(
                "worldtools.log.error.failed_to_save_level",
                resultingFile.path,
                exception.localizedMessage
            )
        }
    }

    /**
     * Mirrors LevelStorageSource.writeSavedData: data/<namespace>/<path>.dat containing the
     * encoded saved data under "data" plus the current DataVersion.
     */
    private fun writeSavedData(session: LevelStorageAccess, path: String, data: Tag) {
        val file = session.getLevelPath(LevelResource.DATA).resolve("minecraft").resolve("$path$DAT_EXTENSION")
        net.minecraft.util.FileUtil.createDirectoriesSafe(file.parent)
        val nbt = CompoundTag().apply {
            put("data", data)
            NbtUtils.addCurrentDataVersion(this)
        }
        NbtIo.writeCompressed(nbt, file)
    }

    /**
     * See [net.minecraft.world.level.storage.PrimaryLevelData.setTagData]
     */
    private fun serializeLevelData() = CompoundTag().apply {
        val player = CaptureManager.lastPlayer ?: mc.player ?: return@apply
        val world = player.level()

        mc.connection?.serverBrand()?.let {
            put("ServerBrands", ListTag().apply {
                add(StringTag.valueOf(it))
            })
        }

        putBoolean("WasModded", false)

        // skip removed features

        PrimaryLevelData.writeVersionTag(this)
        NbtUtils.addCurrentDataVersion(this)

        mc.connection?.listedOnlinePlayers?.find {
            it.profile.id == player.uuid
        }?.let {
            putInt("GameType", it.gameMode.id)
        } ?: putInt("GameType", mc.singleplayerServer?.defaultGameType?.id ?: 0)

        LevelData.RespawnData.CODEC.encodeStart(NbtOps.INSTANCE, world.levelData.respawnData).result().ifPresent {
            put("spawn", it)
        }
        putLong("Time", world.gameTime)
        putLong("LastPlayed", System.currentTimeMillis())
        putString("LevelName", currentLevelName)
        putInt("version", 19133)
        putBoolean("allowCommands", true) // not sure
        putBoolean("initialized", true) // not sure

        val difficulty = LevelSettings.DifficultySettings(
            world.difficulty,
            mc.singleplayerServer?.isHardcore ?: world.levelData.isHardcore,
            false // not sure
        )
        LevelSettings.DifficultySettings.CODEC.encodeStart(NbtOps.INSTANCE, difficulty).result().ifPresent {
            put("difficulty_settings", it)
        }

        // The player itself is saved by PlayerStoreable to players/data/<uuid>.dat
        put("singleplayer_uuid", UUIDUtil.CODEC.encodeStart(NbtOps.INSTANCE, player.uuid).getOrThrow())
    }

    /**
     * Game rules can only be read from the integrated server, in multiplayer only the configured overrides
     * are stored.
     */
    private fun serializeGameRules(): Tag {
        val rules = mc.singleplayerServer?.let { server ->
            GameRules.codec(server.worldData.enabledFeatures())
                .encodeStart(NbtOps.INSTANCE, server.gameRules)
                .flatMap { GameRuleMap.CODEC.parse(NbtOps.INSTANCE, it) }
                .result()
                .orElse(null)
        } ?: GameRuleMap.of()

        val setting = config.world.gameRules
        if (setting.modifyGameRules) {
            rules.set(GameRules.SPAWN_WARDENS, setting.doWardenSpawning)
            if (!setting.doFireTick) rules.set(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0)
            rules.set(GameRules.SPREAD_VINES, setting.doVinesSpread)
            rules.set(GameRules.SPAWN_MOBS, setting.doMobSpawning)
            rules.set(GameRules.ADVANCE_TIME, setting.doDaylightCycle)
            rules.set(GameRules.KEEP_INVENTORY, setting.keepInventory)
            rules.set(GameRules.MOB_GRIEFING, setting.doMobGriefing)
            rules.set(GameRules.SPAWN_WANDERING_TRADERS, setting.doTraderSpawning)
            rules.set(GameRules.SPAWN_PATROLS, setting.doPatrolSpawning)
            rules.set(GameRules.ADVANCE_WEATHER, setting.doWeatherCycle)
        }

        return GameRuleMap.CODEC.encodeStart(NbtOps.INSTANCE, rules).getOrThrow()
    }

    private fun generatorMockNbt() = CompoundTag().apply {
        putByte("bonus_chest", config.world.worldGenerator.bonusChest.toByte())
        putLong("seed", config.world.worldGenerator.seed)
        putByte("generate_features", config.world.worldGenerator.generateFeatures.toByte())

        put("dimensions", CompoundTag().apply {
            CaptureManager.lastWorldKeys.forEach { key ->
                put("minecraft:${key.identifier().path}", CompoundTag().apply {
                    put("generator", generateGenerator(key.identifier().path))

                    when (key.identifier().path) {
                        "the_nether" -> {
                            putString("type", "minecraft:the_nether")
                        }
                        "the_end" -> {
                            putString("type", "minecraft:the_end")
                        }
                        else -> {
                            putString("type", "minecraft:overworld")
                        }
                    }
                })
            }
        })
    }

    private fun generateGenerator(path: String) = CompoundTag().apply {
        when (config.world.worldGenerator.type) {
            GeneratorType.VOID -> voidGenerator()
            GeneratorType.DEFAULT -> defaultGenerator(path)
            GeneratorType.FLAT -> flatGenerator()
        }
    }

    private fun CompoundTag.voidGenerator() {
        put("settings", CompoundTag().apply {
            putByte("features", 1)
            putString("biome", "minecraft:the_void")
            put("layers", ListTag().apply {
                add(CompoundTag().apply {
                    putString("block", "minecraft:air")
                    putInt("height", 1)
                })
            })
            put("structure_overrides", ListTag())
            putByte("lakes", 0)
        })
        putString("type", "minecraft:flat")
    }

    private fun CompoundTag.defaultGenerator(path: String) {
        when (path) {
            "the_nether" -> {
                put("biome_source", CompoundTag().apply {
                    putString("preset", "minecraft:nether")
                    putString("type", "minecraft:multi_noise")
                })
                putString("settings", "minecraft:nether")
                putString("type", "minecraft:noise")
            }
            "the_end" -> {
                put("biome_source", CompoundTag().apply {
                    putString("type", "minecraft:the_end")
                })
                putString("settings", "minecraft:end")
                putString("type", "minecraft:noise")
            }
            else -> {
                put("biome_source", CompoundTag().apply {
                    putString("preset", "minecraft:overworld")
                    putString("type", "minecraft:multi_noise")
                })
                putString("settings", "minecraft:overworld")
                putString("type", "minecraft:noise")
            }
        }
    }

    private fun CompoundTag.flatGenerator() {
        put("settings", CompoundTag().apply {
            putString("biome", "minecraft:plains")
            putByte("features", 0)
            putByte("lakes", 0)
            put("layers", ListTag().apply {
                add(CompoundTag().apply {
                    putString("block", "minecraft:bedrock")
                    putInt("height", 1)
                })
                add(CompoundTag().apply {
                    putString("block", "minecraft:dirt")
                    putInt("height", 2)
                })
                add(CompoundTag().apply {
                    putString("block", "minecraft:grass_block")
                    putInt("height", 1)
                })
            })
            put("structure_overrides", ListTag().apply {
                add(StringTag.valueOf("minecraft:strongholds"))
                add(StringTag.valueOf("minecraft:villages"))
            })
        })
        putString("type", "minecraft:flat")
    }
}
