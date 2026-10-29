package com.andreas.xenon.domain.repository

import com.andreas.xenon.domain.model.ReleaseInfo

/** Sumber informasi pembaruan aplikasi. Implementasinya di data/update; domain hanya tahu kontraknya. */
interface UpdateRepository {
    /**
     * Rilis stabil terbaru. Melempar IOException bila sumber tidak bisa dihubungi atau tidak memberi rilis. 404 juga
     * dilaporkan sebagai galat, karena GitHub memakai 404 untuk repositori privat dan untuk "belum ada rilis".
     */
    suspend fun latestRelease(): ReleaseInfo
}
