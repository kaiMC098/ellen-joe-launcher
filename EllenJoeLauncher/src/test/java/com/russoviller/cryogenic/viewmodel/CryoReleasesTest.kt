package com.russoviller.cryogenic.viewmodel

import com.russoviller.cryogenic.upgrade.parseReleaseApi
import com.russoviller.cryogenic.upgrade.parseReleasePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A API e a página do GitHub têm que dar a mesma release. */
class CryoReleasesTest {
    private val repo = "kaiMC098/ellen-joe-launcher"
    private val down = "https://github.com/$repo/releases/download/EllenJoeLauncher2.0.7hotfix"

    private val api = """{"tag_name":"EllenJoeLauncher2.0.7hotfix","name":"Ellen Joe Launcher r2.0.7 - Hotfix","html_url":"https://github.com/$repo/releases/tag/EllenJoeLauncher2.0.7hotfix",
        "published_at":"2026-12-30T01:02:03Z","body":"### Fixed\n\n- A & B\n- **C** in [D](https://e.f/g)","assets":[
        {"name":"EllenJoeLauncher-r2.0.7-arm64-v8a.apk","browser_download_url":"$down/EllenJoeLauncher-r2.0.7-arm64-v8a.apk","size":2097152},
        {"name":"EllenJoeLauncher-r2.0.7-armeabi-v7a.apk","browser_download_url":"$down/EllenJoeLauncher-r2.0.7-armeabi-v7a.apk","size":2097152}]}"""

    private val page = """<meta property="og:url" content="/$repo/releases/tag/EllenJoeLauncher2.0.7hotfix" />
        <h1 data-view-component="true" class="d-inline">Ellen Joe Launcher r2.0.7 - Hotfix</h1>
        <relative-time class="no-wrap" prefix="" datetime="2026-12-30T01:02:03Z">30 Dec</relative-time>
        <div data-pjax="true" data-test-selector="body-content" class="markdown-body"><h3>Fixed</h3>
<ul>
<li>A &amp; B</li>
<li><strong>C</strong> in <a href="https://e.f/g" rel="nofollow">D</a></li>
</ul></div>"""

    private fun row(name: String) = """<li class="Box-row"><a href="/$repo/releases/download/EllenJoeLauncher2.0.7hotfix/$name" rel="nofollow"><span>$name</span></a>
        <span class="text-sm-left">2 MB</span></li>"""

    @Test
    fun pageMatchesApi() {
        val a = parseReleaseApi(api, "")
        val p = parseReleasePage(page, row("EllenJoeLauncher-r2.0.7-arm64-v8a.apk") + row("EllenJoeLauncher-r2.0.7-armeabi-v7a.apk"), repo)
        assertEquals(a, p)
        val data = remoteDataOf(p!!)
        assertEquals("r2.0.7 HF", data.version)
        assertTrue(data.code > cryoVersionCode("r2.0.7")!!)
        assertTrue(cryoVersionCode("r2.0.0")!! < data.code)
        assertEquals(2, data.files.size)
    }

    @Test
    fun withoutFilesPointsToThePage() {
        val data = remoteDataOf(parseReleasePage(page, "", repo)!!)
        assertEquals("https://github.com/$repo/releases/tag/EllenJoeLauncher2.0.7hotfix", data.files.single().uri)
        assertNull(parseReleasePage("<html>Sign in</html>", "", repo))
    }
}
