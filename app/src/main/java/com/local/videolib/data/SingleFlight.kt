package com.local.videolib.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/** 合并同 key 的加载，单个等待者的取消不影响其他等待者。 */
internal class SingleFlight<K, V>(private val scope: CoroutineScope) {
    private class Request<V>(val task: Deferred<V>, var waiters: Int = 0)

    private val requests = HashMap<K, Request<V>>()
    private val lock = Any()

    suspend fun getOrLoad(key: K, loader: suspend () -> V): V {
        val request = synchronized(lock) {
            val current = requests[key] ?: Request(scope.async(start = CoroutineStart.LAZY) { loader() }).also { created ->
                requests[key] = created
                created.task.invokeOnCompletion {
                    synchronized(lock) {
                        if (requests[key] === created) requests.remove(key)
                    }
                }
            }
            current.waiters++
            current
        }
        // async 的所有者是仓库 scope；await 的取消只结束本次等待。
        // https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/async.html
        try {
            request.task.start()
            return request.task.await()
        } finally {
            synchronized(lock) {
                request.waiters--
                if (request.waiters == 0 && !request.task.isCompleted) {
                    if (requests[key] === request) requests.remove(key)
                    request.task.cancel()
                }
            }
        }
    }
}
