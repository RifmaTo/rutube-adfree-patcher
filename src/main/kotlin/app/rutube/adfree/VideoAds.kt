package app.rutube.adfree

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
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
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import org.w3c.dom.Element

private const val EXO_PLAYER = "Landroidx/media3/exoplayer/ExoPlayer;"

private val rutube = Compatibility(
    name = "RUTUBE",
    packageName = "ru.rutube.app",
    apkFileType = ApkFileType.APK,
    targets = listOf(AppTarget(version = "31.22.0-rustore", isExperimental = true)),
)

internal fun <T> uniqueMatch(matches: List<T>, label: String): T =
    matches.singleOrNull() ?: throw PatchException("$label: expected exactly one match, found ${matches.size}")

private fun Instruction.stringReference(): String? =
    ((this as? ReferenceInstruction)?.reference as? StringReference)?.string

private fun Instruction.methodReference(): MethodReference? =
    (this as? ReferenceInstruction)?.reference as? MethodReference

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
    val branch = instructions.firstOrNull() as? OneRegisterInstruction ?: return false
    if (branch.opcode != Opcode.IF_NEZ || branch.registerA != implementation.registerCount - 2) return false
    val adConstructors = instructions.filter { it.opcode == Opcode.INVOKE_DIRECT }
        .mapNotNull { it.methodReference() }
        .filter { it.name == "<init>" && it.parameterTypes.map(CharSequence::toString) ==
            listOf("Ljava/lang/String;", playlistType, EXO_PLAYER) }
    return adConstructors.size == 1 && instructions.count { it.opcode == Opcode.RETURN_OBJECT } == 2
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
        val selector = uniqueMatch(selectors, "Client video ad selector")
        val owner = mutableClassDefBy(selector.definingClass)
        val mutable = uniqueMatch(owner.methods.filter {
            it.name == selector.name && it.parameterTypes == selector.parameterTypes &&
                it.returnType == selector.returnType
        }, "Mutable client video ad selector")

        val first = mutable.implementation!!.instructions.first() as OneRegisterInstruction
        mutable.addInstruction(0, "const/16 v${first.registerA}, 0x0")
        println("Client video ad selector: ${selector.definingClass}->${selector.name}; playlist=$playlistType.")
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
