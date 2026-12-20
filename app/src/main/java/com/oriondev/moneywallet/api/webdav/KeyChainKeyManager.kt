/*
 * Copyright (c) 2026.
 *
 * This file is part of MoneyWallet.
 *
 * MoneyWallet is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * MoneyWallet is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with MoneyWallet.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.oriondev.moneywallet.api.webdav

import android.content.Context
import android.security.KeyChain
import android.security.KeyChainException

import java.net.Socket
import java.security.Principal
import java.security.PrivateKey
import java.security.cert.X509Certificate

import javax.net.ssl.SSLEngine
import javax.net.ssl.X509ExtendedKeyManager

internal class KeyChainKeyManager(
        private val mAlias: String,
        private val mKey: PrivateKey,
        private val mChain: Array<X509Certificate>
) : X509ExtendedKeyManager() {

    override fun chooseClientAlias(keyType: Array<String>?, issuers: Array<Principal>?, socket: Socket?): String {
        return mAlias
    }

    override fun chooseEngineClientAlias(keyType: Array<String>?, issuers: Array<Principal>?, engine: SSLEngine?): String {
        return mAlias
    }

    override fun getClientAliases(keyType: String?, issuers: Array<Principal>?): Array<String> {
        return arrayOf(mAlias)
    }

    override fun getCertificateChain(alias: String?): Array<X509Certificate>? {
        return if (alias == mAlias) mChain else null
    }

    override fun getPrivateKey(alias: String?): PrivateKey? {
        return if (alias == mAlias) mKey else null
    }

    override fun chooseServerAlias(keyType: String?, issuers: Array<Principal>?, socket: Socket?): String? {
        return null
    }

    override fun getServerAliases(keyType: String?, issuers: Array<Principal>?): Array<String>? {
        return null
    }

    companion object {

        @JvmStatic
        @Throws(WebDAVException::class)
        fun load(context: Context, alias: String): KeyChainKeyManager {
            val key: PrivateKey?
            val chain: Array<X509Certificate>?
            try {
                key = KeyChain.getPrivateKey(context, alias)
                chain = KeyChain.getCertificateChain(context, alias)
            } catch (e: KeyChainException) {
                throw ClientCertificateMissingException(e)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                throw WebDAVException("Interrupted while reading the client certificate", e, true)
            }
            if (key == null || chain == null || chain.isEmpty()) {
                throw ClientCertificateMissingException(null)
            }
            return KeyChainKeyManager(alias, key, chain)
        }
    }
}
