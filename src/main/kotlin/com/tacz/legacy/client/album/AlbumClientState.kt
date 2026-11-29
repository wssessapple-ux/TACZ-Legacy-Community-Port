package com.tacz.legacy.client.album

/**
 * 客户端缓存的已收录图纸集：目标资源 id → 档位。
 * 由服务端 [com.tacz.legacy.common.network.message.event.ServerMessageAlbumSync] 写入。
 */
internal object AlbumClientState {
    @JvmField
    var entries: Map<String, String> = emptyMap()
}
