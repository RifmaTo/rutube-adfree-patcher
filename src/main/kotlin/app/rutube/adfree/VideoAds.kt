package app.rutube.adfree

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.resourcePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference
import org.w3c.dom.Element

private const val EXO_PLAYER = "Landroidx/media3/exoplayer/ExoPlayer;"
private const val FEED_AD_ADAPTER = "Lru/rutube/rutubecore/ui/adapter/feed/ads/a;"
private const val RECOMMENDATION_AD_ITEM =
    "Lru/rutube/player/plugin/rutube/description/feature/widget/recommendation/data/model/RecommendationItemResponse\$RecommendationAdBannerItem;"
private const val ADS_VIEW_EXCEPTION = "Lru/rutube/rutubecore/ui/adapter/feed/ads/AdsViewException;"

private val rutube = Compatibility(
    name = "RUTUBE",
    packageName = "ru.rutube.app",
    apkFileType = ApkFileType.APK,
    targets = listOf(
        AppTarget(version = "31.22.0-rustore", isExperimental = true),
        AppTarget(version = "31.22.0.TV-general", isExperimental = true),
    ),
)

internal fun <T> uniqueMatch(matches: List<T>, label: String): T =
    matches.singleOrNull() ?: throw PatchException("$label: expected exactly one match, found ${matches.size}")

private fun Instruction.stringReference(): String? =
    ((this as? ReferenceInstruction)?.reference as? StringReference)?.string

private fun Instruction.methodReference(): MethodReference? =
    (this as? ReferenceInstruction)?.reference as? MethodReference

private fun Instruction.typeReference(): String? =
    ((this as? ReferenceInstruction)?.reference as? TypeReference)?.type

private fun Instruction.registers(): List<Int> = when (this) {
    is FiveRegisterInstruction -> listOf(registerC, registerD, registerE, registerF, registerG).take(registerCount)
    is RegisterRangeInstruction -> (startRegister until startRegister + registerCount).toList()
    else -> emptyList()
}

internal fun Method.hasPlaylistMarkers(): Boolean {
    if (name != "toString" || returnType != "Ljava/lang/String;" || parameterTypes.isNotEmpty()) return false
    val strings = implementation?.instructions?.mapNotNull { it.stringReference() } ?: return false
    return strings.any { it.startsWith("AdvertItemPlaylist:\npreroll") } &&
        strings.any { "midrolls(pp)" in it } &&
        strings.any { "midrolls(wt)" in it } &&
        strings.any { "postroll" in it }
}

internal fun isAdSelector(method: Method, playlistType: String): Boolean {
    if (method.accessFlags and 0x8 != 0 || method.returnType != "Ljava/lang/Object;" || method.parameterTypes.size != 2 ||
        method.parameterTypes.first() != playlistType || method.parameterTypes.last().firstOrNull() != 'L'
    ) return false
    val implementation = method.implementation ?: return false
    val instructions = implementation.instructions.toList()
    val branchIndex = when (instructions.firstOrNull()?.opcode) {
        Opcode.IF_NEZ -> 0
        Opcode.CONST_4, Opcode.CONST_16 -> 1
        else -> return false
    }
    val branch = instructions.getOrNull(branchIndex) as? OneRegisterInstruction ?: return false
    if (branch.opcode != Opcode.IF_NEZ || branch.registerA != implementation.registerCount - 2) return false
    val adConstructors = instructions.filter { it.opcode == Opcode.INVOKE_DIRECT }
        .mapNotNull { it.methodReference() }
        .filter { it.name == "<init>" && it.parameterTypes.map(CharSequence::toString) ==
            listOf("Ljava/lang/String;", playlistType, EXO_PLAYER) }
    return adConstructors.size == 1 && instructions.count { it.opcode == Opcode.RETURN_OBJECT } == 2
}

/**
 * TV builds select the no-ad implementation by branching on the playlist
 * object before constructing the ad scheduler. The method is deliberately
 * fingerprinted by its control-flow and constructor signature, not by its
 * obfuscated class or method name.
 */
internal fun tvAdScheduleBranchCandidates(method: Method, playlistType: String): List<Int> {
    val instructions = method.implementation?.instructions?.toList() ?: return emptyList()
    val constructors = instructions.withIndex().mapNotNull { (index, instruction) ->
        if (instruction.opcode != Opcode.INVOKE_DIRECT) return@mapNotNull null
        val reference = instruction.methodReference() ?: return@mapNotNull null
        if (reference.name != "<init>" || reference.parameterTypes.map(CharSequence::toString) !=
            listOf("Ljava/lang/String;", playlistType, EXO_PLAYER)
        ) return@mapNotNull null
        Triple(index, reference, instruction.registers())
    }
    return instructions.withIndex().mapNotNull { (branchIndex, instruction) ->
        val branch = instruction as? OneRegisterInstruction ?: return@mapNotNull null
        if (branch.opcode != Opcode.IF_NEZ) return@mapNotNull null
        val match = constructors.singleOrNull { (constructorIndex, reference, registers) ->
            constructorIndex > branchIndex &&
                registers.getOrNull(2) == branch.registerA &&
                instructions.subList(branchIndex + 1, constructorIndex).any {
                    it.opcode == Opcode.NEW_INSTANCE && it.typeReference() == reference.definingClass
                }
        } ?: return@mapNotNull null
        match.first.let { branchIndex }
    }
}

internal fun ClassDef.feedAdRenderCandidates(): List<Method> {
    if (type != FEED_AD_ADAPTER) return emptyList()
    return methods.filter { method ->
        if (method.returnType != "V") return@filter false
        val instructions = method.implementation?.instructions?.toList() ?: return@filter false
        val references = instructions.mapNotNull { it.methodReference() }
        references.any {
            it.name == "getCode" && it.parameterTypes.isEmpty() && it.returnType == "Ljava/lang/String;"
        } && instructions.any { it.typeReference() == ADS_VIEW_EXCEPTION }
    }
}

internal fun bannerRuleFetchCandidates(clazz: ClassDef): List<Method> {
    val fieldTypes = clazz.fields.map { it.type }.toSet()
    return clazz.methods.filter { method ->
        if (method.name != "b" || method.returnType != "Ljava/lang/Object;" ||
            method.parameterTypes.size != 2 || method.parameterTypes.first() != "Ljava/lang/String;"
        ) return@filter false
        val instructions = method.implementation?.instructions?.toList() ?: return@filter false
        instructions.mapNotNull { it.methodReference() }.any { reference ->
            reference.name == "a" && reference.definingClass in fieldTypes &&
                reference.returnType == "Ljava/lang/Object;" && reference.parameterTypes.size == 10 &&
                reference.parameterTypes.dropLast(1).all { it == "Ljava/lang/String;" }
        }
    }
}

internal fun recommendationAdBranchCandidates(method: Method): List<Int> {
    val instructions = method.implementation?.instructions?.toList() ?: return emptyList()
    return instructions.withIndex().mapNotNull { (index, instruction) ->
        if (instruction.opcode != Opcode.INSTANCE_OF || instruction.typeReference() != RECOMMENDATION_AD_ITEM) {
            return@mapNotNull null
        }
        val instanceOf = instruction as? TwoRegisterInstruction ?: return@mapNotNull null
        val branch = instructions.getOrNull(index + 1) as? OneRegisterInstruction ?: return@mapNotNull null
        if (branch.opcode == Opcode.IF_EQZ && branch.registerA == instanceOf.registerA) index + 1 else null
    }
}

@Suppress("unused")
val disableClientVideoAdsPatch = bytecodePatch(
    name = "Disable client video ad scheduling",
    description = "Uses the player's existing empty schedule path for client pre-roll, mid-roll and post-roll.",
    default = false,
) {
    compatibleWith(rutube)

    execute {
        val playlists = mutableListOf<ClassDef>()
        classDefForEach { clazz ->
            if (clazz.methods.any { it.hasPlaylistMarkers() }) playlists.add(clazz)
        }
        val playlistType = uniqueMatch(playlists, "In-stream ad playlist").type

        val selectors = mutableListOf<Method>()
        classDefForEach { clazz ->
            clazz.methods.filterTo(selectors) { isAdSelector(it, playlistType) }
        }
        if (selectors.size == 1) {
            val selector = selectors.single()
            val owner = mutableClassDefBy(selector.definingClass)
            val mutable = uniqueMatch(owner.methods.filter {
                it.name == selector.name && it.parameterTypes == selector.parameterTypes &&
                    it.returnType == selector.returnType
            }, "Mutable client video ad selector")

            val first = mutable.implementation!!.instructions.first() as OneRegisterInstruction
            mutable.addInstruction(0, "const/16 v${first.registerA}, 0x0")
            println("Client video ad selector: ${selector.definingClass}->${selector.name}; playlist=$playlistType.")
        } else if (selectors.isEmpty()) {
            val tvBranches = mutableListOf<Pair<Method, Int>>()
            classDefForEach { clazz ->
                clazz.methods.forEach { method ->
                    tvAdScheduleBranchCandidates(method, playlistType).forEach { index ->
                        tvBranches += method to index
                    }
                }
            }
            val (method, branchIndex) = uniqueMatch(tvBranches, "TV client video ad branch")
            val owner = mutableClassDefBy(method.definingClass)
            val mutable = uniqueMatch(owner.methods.filter {
                it.name == method.name && it.parameterTypes == method.parameterTypes &&
                    it.returnType == method.returnType
            }, "Mutable TV client video ad branch")
            val branch = mutable.implementation!!.instructions.toList()[branchIndex] as OneRegisterInstruction
            mutable.addInstruction(branchIndex, "const/4 v${branch.registerA}, 0x0")
            println("TV client video ad branch: ${method.definingClass}->${method.name}; playlist=$playlistType.")
        } else {
            throw PatchException("Client video ad selector: expected one mobile selector or one TV branch, found ${selectors.size} selectors.")
        }
    }
}

@Suppress("unused")
val disableBannerAdSurfacesPatch = bytecodePatch(
    name = "Disable banner ad surfaces",
    description = "Stops banner-rule acquisition and skips HTML/native/recommendation ad rendering entrypoints.",
    default = false,
) {
    compatibleWith(rutube)

    execute {
        val feed = mutableListOf<Pair<ClassDef, Method>>()
        val bannerRuleFetches = mutableListOf<Pair<ClassDef, Method>>()
        val recommendationBranches = mutableListOf<Pair<Method, Int>>()
        val recommendationMethods = mutableListOf<Method>()
        classDefForEach { clazz ->
            clazz.feedAdRenderCandidates().forEach { feed += clazz to it }
            bannerRuleFetchCandidates(clazz).forEach { bannerRuleFetches += clazz to it }
            clazz.methods.forEach { method ->
                val branches = recommendationAdBranchCandidates(method)
                branches.forEach { index ->
                    recommendationBranches += method to index
                }
                if (branches.isNotEmpty()) recommendationMethods += method
            }
        }

        val (feedClass, feedMethod) = uniqueMatch(feed, "Feed ad rendering entrypoint")
        mutableClassDefBy(feedClass).let { mutableClass ->
            val mutable = uniqueMatch(mutableClass.methods.filter {
                it.name == feedMethod.name && it.parameterTypes == feedMethod.parameterTypes &&
                    it.returnType == feedMethod.returnType
            }, "Mutable feed ad rendering entrypoint")
            mutable.addInstruction(0, "return-void")
        }

        val (ruleClass, ruleMethod) = uniqueMatch(bannerRuleFetches, "Banner rule fetch wrapper")
        mutableClassDefBy(ruleClass).let { mutableClass ->
            val mutable = uniqueMatch(mutableClass.methods.filter {
                it.name == ruleMethod.name && it.parameterTypes == ruleMethod.parameterTypes &&
                    it.returnType == ruleMethod.returnType
            }, "Mutable banner rule fetch wrapper")
            mutable.addInstructions(0, "const/4 v0, 0x0\nreturn-object v0")
        }

        if (recommendationBranches.size !in setOf(0, 3)) {
            throw PatchException(
                "Recommendation ad branches: expected zero (TV) or three (mobile) matches, found ${recommendationBranches.size}"
            )
        }
        recommendationMethods.forEach { method ->
                val owner = mutableClassDefBy(method.definingClass)
                val mutable = uniqueMatch(owner.methods.filter {
                    it.name == method.name && it.parameterTypes == method.parameterTypes &&
                        it.returnType == method.returnType
                }, "Mutable recommendation ad branch")
                while (true) {
                    val remaining = recommendationAdBranchCandidates(mutable)
                    if (remaining.isEmpty()) break
                    val branchIndex = remaining.max()
                    val branch = mutable.implementation!!.instructions.toList()[branchIndex] as OneRegisterInstruction
                    mutable.addInstruction(branchIndex, "const/4 v${branch.registerA}, 0x0")
                    if (recommendationAdBranchCandidates(mutable).size >= remaining.size) {
                        throw PatchException("Recommendation ad branch: insertion did not remove the matched branch.")
                    }
                }
                println("Recommendation ad branches: ${method.definingClass}->${method.name} (${recommendationAdBranchCandidates(mutable).size} remaining).")
        }
        if (recommendationBranches.isEmpty()) {
            println("Recommendation ad branch: not present in this target; feed adapter is the only renderer.")
        }

        println("Banner ad surfaces: feed=${feedClass.type}->${feedMethod.name}; rules=${ruleClass.type}->${ruleMethod.name}.")
    }
}

@Suppress("unused")
val removeAdvertisingIdPatch = resourcePatch(
    name = "Remove advertising ID permissions",
    description = "Removes Google AD_ID and Android AdServices advertising ID permissions from the manifest.",
    default = false,
) {
    compatibleWith(rutube)
    execute {
        val names = setOf(
            "com.google.android.gms.permission.AD_ID",
            "android.permission.ACCESS_ADSERVICES_AD_ID",
        )
        document("AndroidManifest.xml").use { manifest ->
            val permissions = manifest.documentElement.getElementsByTagName("uses-permission")
            val matches = (0 until permissions.length).map { permissions.item(it) as Element }
                .filter { it.getAttributeNS("http://schemas.android.com/apk/res/android", "name") in names }
            if (matches.size != names.size || matches.map {
                    it.getAttributeNS("http://schemas.android.com/apk/res/android", "name")
                }.toSet() != names
            ) throw PatchException("Advertising ID permission declarations changed.")
            matches.forEach { it.parentNode.removeChild(it) }
        }
    }
}
