/*
 * Copyright (c) 2018.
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

import com.oriondev.moneywallet.model.WebDAVFile

import org.junit.Test

import java.io.ByteArrayInputStream
import java.nio.charset.Charset

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.mockito.Mockito.mock

import okhttp3.Protocol

import java.security.PrivateKey
import java.security.cert.X509Certificate

/**
 * Covers the parts of the WebDAV client that do not touch the network: URL handling and the
 * PROPFIND response parser. Those are where the interoperability bugs live, because servers
 * disagree about href shape and namespace prefixes while the HTTP verbs themselves are trivial.
 */
class WebDAVClientTest {

    @Throws(Exception::class)
    private fun parse(xml: String, basePath: String, requestedPath: String): List<WebDAVFile> {
        return WebDAVClient.parsePropfind(
                ByteArrayInputStream(xml.toByteArray(Charset.forName("UTF-8"))),
                basePath,
                requestedPath
        )
    }

    @Test
    fun normalizeBaseUrl_alwaysEndsWithExactlyOneSlash() {
        assertEquals("https://cloud.example.org/dav/", WebDAVClient.normalizeBaseUrl("https://cloud.example.org/dav"))
        assertEquals("https://cloud.example.org/dav/", WebDAVClient.normalizeBaseUrl("https://cloud.example.org/dav/"))
        assertEquals("https://cloud.example.org/dav/", WebDAVClient.normalizeBaseUrl("https://cloud.example.org/dav///"))
        assertEquals("https://cloud.example.org/dav/", WebDAVClient.normalizeBaseUrl("  https://cloud.example.org/dav  "))
    }

    @Test
    fun encodePath_escapesSegmentsButKeepsSeparators() {
        assertEquals("backups/my%20backup.zip", WebDAVClient.encodePath("backups/my backup.zip"))
        assertEquals("a/b/c.zip", WebDAVClient.encodePath("a/b/c.zip"))
        assertEquals("", WebDAVClient.encodePath(""))
    }

    @Test
    fun encodePath_escapesNonAsciiRatherThanSendingItRaw() {
        assertEquals("d%C3%A9penses/f%C3%A9vrier.zip", WebDAVClient.encodePath("dépenses/février.zip"))
    }

    @Test
    fun encodePath_usesPercentTwentyNotPlusForSpaces() {
        assertFalse(WebDAVClient.encodePath("two words").contains("+"))
    }

    @Test
    fun hrefToRelativePath_handlesAbsoluteUrlAndAbsolutePathForms() {
        assertEquals("backups/one.zip",
                WebDAVClient.hrefToRelativePath("https://cloud.example.org/dav/backups/one.zip", "/dav/"))
        assertEquals("backups/one.zip",
                WebDAVClient.hrefToRelativePath("/dav/backups/one.zip", "/dav/"))
    }

    @Test
    fun hrefToRelativePath_decodesAndTrimsTrailingSlashOnCollections() {
        assertEquals("my backup", WebDAVClient.hrefToRelativePath("/dav/my%20backup/", "/dav/"))
    }

    @Test
    fun trimSlashes_stripsBothEnds() {
        assertEquals("a/b", WebDAVClient.trimSlashes("/a/b/"))
        assertEquals("", WebDAVClient.trimSlashes("/"))
        assertEquals("", WebDAVClient.trimSlashes(null))
    }

    @Test
    fun nameOf_takesTheLastSegment() {
        assertEquals("one.zip", WebDAVClient.nameOf("backups/one.zip"))
        assertEquals("one.zip", WebDAVClient.nameOf("one.zip"))
    }

    @Test
    @Throws(Exception::class)
    fun parsePropfind_readsChildrenAndDropsTheRequestedFolderItself() {
        val xml = ("<?xml version=\"1.0\"?>"
                + "<d:multistatus xmlns:d=\"DAV:\">"
                + "  <d:response><d:href>/dav/backups/</d:href><d:propstat><d:prop>"
                + "    <d:resourcetype><d:collection/></d:resourcetype>"
                + "  </d:prop></d:propstat></d:response>"
                + "  <d:response><d:href>/dav/backups/one.zip</d:href><d:propstat><d:prop>"
                + "    <d:resourcetype/><d:getcontentlength>1234</d:getcontentlength>"
                + "  </d:prop></d:propstat></d:response>"
                + "  <d:response><d:href>/dav/backups/nested/</d:href><d:propstat><d:prop>"
                + "    <d:resourcetype><d:collection/></d:resourcetype>"
                + "  </d:prop></d:propstat></d:response>"
                + "</d:multistatus>")

        val files = parse(xml, "/dav/", "backups")

        assertEquals(2, files.size)
        assertEquals("one.zip", files.get(0).getName())
        assertEquals("backups/one.zip", files.get(0).getPath())
        assertEquals(1234L, files.get(0).getSize())
        assertFalse(files.get(0).isDirectory())
        assertEquals("nested", files.get(1).getName())
        assertTrue(files.get(1).isDirectory())
        assertEquals(0L, files.get(1).getSize())
    }

    /**
     * The reason the parser is namespace aware. Nextcloud, ownCloud and mod_dav do not agree on the
     * prefix, so matching the literal tag text would work against one server and fail against the
     * next.
     */
    @Test
    @Throws(Exception::class)
    fun parsePropfind_ignoresTheNamespacePrefixTheServerChose() {
        val xml = ("<?xml version=\"1.0\"?>"
                + "<D:multistatus xmlns:D=\"DAV:\" xmlns:lp1=\"DAV:\">"
                + "  <D:response><D:href>https://host.example.org/dav/two.zip</D:href><D:propstat><D:prop>"
                + "    <lp1:resourcetype/><lp1:getcontentlength>7</lp1:getcontentlength>"
                + "  </D:prop></D:propstat></D:response>"
                + "</D:multistatus>")

        val files = parse(xml, "/dav/", "")

        assertEquals(1, files.size)
        assertEquals("two.zip", files.get(0).getName())
        assertEquals(7L, files.get(0).getSize())
    }

    @Test
    @Throws(Exception::class)
    fun parsePropfind_decodesPercentEncodedNames() {
        val xml = ("<?xml version=\"1.0\"?>"
                + "<d:multistatus xmlns:d=\"DAV:\">"
                + "  <d:response><d:href>/dav/my%20backup.zip</d:href><d:propstat><d:prop>"
                + "    <d:resourcetype/><d:getcontentlength>3</d:getcontentlength>"
                + "  </d:prop></d:propstat></d:response>"
                + "</d:multistatus>")

        val files = parse(xml, "/dav/", "")

        assertEquals(1, files.size)
        assertEquals("my backup.zip", files.get(0).getName())
    }

    @Test
    @Throws(Exception::class)
    fun parsePropfind_survivesAMissingContentLength() {
        val xml = ("<?xml version=\"1.0\"?>"
                + "<d:multistatus xmlns:d=\"DAV:\">"
                + "  <d:response><d:href>/dav/odd.zip</d:href><d:propstat><d:prop>"
                + "    <d:resourcetype/>"
                + "  </d:prop></d:propstat></d:response>"
                + "</d:multistatus>")

        val files = parse(xml, "/dav/", "")

        assertEquals(1, files.size)
        assertEquals(0L, files.get(0).getSize())
    }

    @Test
    fun list_whenTheClientCertificateIsGone_failsWithTheCertificateErrorOnEveryRequest() {
        val client = WebDAVClient("https://webdav.invalid/dav", "user", "secret") {
            throw ClientCertificateMissingException(null)
        }

        for (attempt in 1..2) {
            try {
                client.list("")
                fail("expected attempt $attempt to stop on the missing certificate")
            } catch (e: ClientCertificateMissingException) {
                assertTrue(e.isRecoverable())
            }
        }
    }

    @Test
    fun http_withAClientCertificate_usesHttp11Only() {
        val manager = KeyChainKeyManager("tallybook-client", mock(PrivateKey::class.java),
                arrayOf(mock(X509Certificate::class.java)))
        val client = WebDAVClient("https://webdav.invalid/dav", "user", "secret") { manager }

        assertEquals(listOf(Protocol.HTTP_1_1), client.http().protocols)
    }

    @Test
    fun http_withoutAClientCertificate_keepsHttp2() {
        val client = WebDAVClient("https://webdav.invalid/dav", "user", "secret")

        assertTrue(client.http().protocols.contains(Protocol.HTTP_2))
    }

    @Test
    fun keyChainKeyManager_offersTheChosenKeyAndChainForTheAliasItChooses() {
        val key = mock(PrivateKey::class.java)
        val chain = arrayOf(mock(X509Certificate::class.java))
        val manager = KeyChainKeyManager("tallybook-client", key, chain)

        val alias = manager.chooseClientAlias(arrayOf("RSA", "EC"), null, null)

        assertSame(key, manager.getPrivateKey(alias))
        assertSame(chain, manager.getCertificateChain(alias))
        assertNull(manager.getPrivateKey("another"))
    }
}
