package net.streamlinecloud.backend.util

import java.security.SecureRandom
import kotlin.random.Random
import kotlin.random.asKotlinRandom

/*
 * Generates human-readable ids based on nouns and adjectives. Used for node names. May be used for server names.
 * **example: eager-eagle-578**
 */
class HumanReadableIdGenerator() {

    private val random: Random = SecureRandom().asKotlinRandom()

    private val adjectives: List<String> = listOf(
        "able", "active", "agile", "alert", "amazing", "ancient", "arctic", "bold", "brave", "breezy", "bright",
        "brisk", "calm", "careful", "charming", "cheerful", "clever", "cool", "cozy", "crisp", "curious", "daring",
        "eager", "elegant", "fancy", "fast", "fierce", "fluffy", "friendly", "gentle", "giant", "golden", "happy",
        "honest", "humble", "jolly", "kind", "lazy", "lively", "lucky", "magic", "mellow", "mighty", "noble",
        "proud", "quick", "quiet", "rapid", "royal", "shiny", "silent", "sleepy", "smart", "sunny", "swift", "witty"
    );

    private val nouns: List<String> = listOf(
        "ant", "bat", "bear", "bee", "bird", "boar", "bull", "camel", "cat", "cobra", "cow", "crab", "crane", "crow",
        "deer", "dog", "dolphin", "dove", "dragon", "duck", "eagle", "eel", "elk", "falcon", "finch", "fish", "fox",
        "frog", "gecko", "goat", "goose", "hawk", "hen", "heron", "horse", "hound", "jaguar", "koala", "lamb", "lark",
        "lion", "lizard", "llama", "lynx", "mole", "moose", "moth", "mouse", "mule", "newt", "otter", "owl", "ox",
        "panda", "parrot", "pelican", "penguin", "pig", "pony", "puma", "quail", "rabbit", "raven", "robin", "seal",
        "shark", "sheep", "snail", "snake", "sparrow", "spider", "squid", "stork", "swan", "tiger", "toad", "trout",
        "turkey", "turtle", "walrus", "whale", "wolf", "wombat", "yak", "zebra",
        "anchor", "apple", "arrow", "balloon", "banana", "basket", "bell", "bench", "bottle", "bridge", "brush",
        "bucket", "button", "cake", "candle", "canoe", "castle", "chair", "cherry", "clock", "cloud", "coin", "comet",
        "compass", "cookie", "crown", "diamond", "door", "drum", "feather", "flag", "flute", "forest", "garden",
        "guitar", "hammer", "harbor", "hill", "island", "jacket", "kettle", "key", "kite", "ladder", "lamp", "lantern",
        "leaf", "lemon", "magnet", "map", "meadow", "mirror", "moon", "mountain", "needle", "ocean", "onion", "peach",
        "pearl", "piano", "pillow", "pizza", "planet", "rainbow", "river", "rocket", "rose", "sail", "sand", "shell",
        "ship", "spoon", "star", "stone", "storm", "sun", "table", "tent", "tower", "train", "tree", "tulip",
        "umbrella", "valley", "violin", "wagon", "window", "wizard"
    );

    private val generatedIds: ArrayList<String> = arrayListOf()

    fun next(): String {
        repeat(20) {
            val id = "${adjectives.random(random)}-${nouns.random(random)}"

            if (!generatedIds.contains(id)) {
                generatedIds.add(id)
                return id
            }
        }
        while (true) {
            val id = "${adjectives.random(random)}-${nouns.random(random)}-${random.nextInt(100, 1000)}"
            return id
        }
    }

}