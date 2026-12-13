package app.rutube.adfree

import com.android.tools.smali.dexlib2.DexFileFactory
import com.android.tools.smali.dexlib2.Opcodes
import java.io.File

fun main(args: Array<String>) {
    require(args.size == 1) { "Usage: ProbeKt APK" }
    val container = DexFileFactory.loadDexContainer(File(args.single()), Opcodes.getDefault())
    val classes = container.dexEntryNames.flatMap { name ->
        requireNotNull(container.getEntry(name)).dexFile.classes
    }
    val playlists = classes.filter { clazz -> clazz.methods.any { it.hasPlaylistMarkers() } }
    println("DEX: ${container.dexEntryNames.joinToString()}")
    println("Playlists: ${playlists.size}")
    val playlist = uniqueMatch(playlists, "In-stream ad playlist")
    val selectors = classes.flatMap { clazz ->
        clazz.methods.filter { isAdSelector(it, playlist.type) }
    }
    println("Video selectors: ${selectors.size}")
    if (selectors.size == 1) {
        val selector = selectors.single()
        println("Playlist type: ${playlist.type}")
        println("Selector: ${selector.definingClass}->${selector.name}(${selector.parameterTypes.joinToString("")})${selector.returnType}")
        val opcodes = selector.implementation!!.instructions.joinToString(" ") { it.opcode.name }
        println("Selector opcodes: $opcodes")
    } else if (selectors.isEmpty()) {
        val branches = classes.flatMap { clazz ->
            clazz.methods.flatMap { method ->
                tvAdScheduleBranchCandidates(method, playlist.type).map { method to it }
            }
        }
        println("TV ad schedule branches: ${branches.size}")
        branches.forEach { (method, index) ->
            println("TV branch: ${method.definingClass}->${method.name}(${method.parameterTypes.joinToString("")})${method.returnType} at instruction $index")
        }
    } else {
        println("Review changed registers and branches before enabling this APK.")
    }

    val feed = classes.flatMap { clazz -> clazz.feedAdRenderCandidates().map { clazz to it } }
    println("Feed ad renderers: ${feed.size}")
    feed.forEach { (clazz, method) ->
        println("Feed renderer: ${clazz.type}->${method.name}(${method.parameterTypes.joinToString("")})${method.returnType}")
    }
    val ruleFetches = classes.flatMap { clazz -> bannerRuleFetchCandidates(clazz).map { clazz to it } }
    println("Banner rule fetch wrappers: ${ruleFetches.size}")
    ruleFetches.forEach { (clazz, method) ->
        println("Banner rules: ${clazz.type}->${method.name}(${method.parameterTypes.joinToString("")})${method.returnType}")
    }
    val recommendationBranches = classes.flatMap { clazz ->
        clazz.methods.flatMap { method ->
            recommendationAdBranchCandidates(method).map { method to it }
        }
    }
    println("Recommendation ad branches: ${recommendationBranches.size}")
    recommendationBranches.forEach { (method, index) ->
        println("Recommendation branch: ${method.definingClass}->${method.name} at instruction $index")
    }
}
