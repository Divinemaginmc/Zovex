package com.divinemaginmc.zovex.data.favorite

import com.divinemaginmc.zovex.data.db.entity.FavoriteEntity
import com.divinemaginmc.zovex.data.model.FavoriteType

interface FavoriteAdapter<T> {
    val type: FavoriteType

    fun buildRefKey(target: T): String

    fun buildFavoriteEntity(
        target: T,
        existing: FavoriteEntity? = null,
        now: Long = System.currentTimeMillis()
    ): FavoriteEntity
}
