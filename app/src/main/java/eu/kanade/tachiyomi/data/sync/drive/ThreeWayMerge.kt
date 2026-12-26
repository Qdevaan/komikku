package eu.kanade.tachiyomi.data.sync.drive

/** Brings the changes of two phones together, knowing what both had after the last sync. */
object ThreeWayMerge {

    /**
     * What only one side added, changed or removed since [base] is taken over. If both changed the same thing, the
     * local change stays.
     */
    fun <K, V : Any> merge(base: Map<K, V>, local: Map<K, V>, remote: Map<K, V>): Map<K, V> {
        // The order can mean something too, so take it from the side that changed something
        val keys = if (local == base && local.keys.toList() == base.keys.toList()) {
            remote.keys + local.keys
        } else {
            local.keys + remote.keys
        }
        return buildMap {
            keys.forEach { key ->
                val value = if (local[key] == base[key]) remote[key] else local[key]
                if (value != null) put(key, value)
            }
        }
    }
}
