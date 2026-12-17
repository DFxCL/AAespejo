package com.orionweb.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubRepoTest {
    private fun official(url: String) = GitHubRepo.isOfficialReleaseUrl(url)

    @Test
    fun acceptsTheApkOfTheRepositoryReleases() {
        assertTrue(official("https://github.com/DFxCL/AAespejo/releases/download/orionweb-1.0.7/OrionWeb.apk"))
        assertTrue(official("https://GitHub.com/dfxcl/aaespejo/releases/download/orionweb-1.0.7/OrionWeb.apk"))
    }

    @Test
    fun refusesOtherRepositoriesAndShapes() {
        assertFalse(official("https://github.com/otro/AAespejo/releases/download/orionweb-1.0.7/OrionWeb.apk"))
        assertFalse(official("https://github.com/DFxCL/otro/releases/download/orionweb-1.0.7/OrionWeb.apk"))
        assertFalse(official("https://github.com/DFxCL/AAespejo/releases"))
        assertFalse(official("https://github.com/DFxCL/AAespejo/archive/refs/heads/main.zip"))
        assertFalse(official("http://github.com/DFxCL/AAespejo/releases/download/orionweb-1.0.7/OrionWeb.apk"))
        assertFalse(official("https://github.com:444/DFxCL/AAespejo/releases/download/orionweb-1.0.7/OrionWeb.apk"))
        assertFalse(official("https://user@github.com/DFxCL/AAespejo/releases/download/orionweb-1.0.7/OrionWeb.apk"))
    }

    @Test
    fun refusesPathTricks() {
        assertFalse(official("https://github.com/DFxCL/AAespejo/releases/download/../../../evil/repo/raw/main/a.apk"))
        assertFalse(official("https://github.com/DFxCL/AAespejo/releases/download/%2e%2e/%2e%2e/evil/a.apk"))
        assertFalse(official("https://github.com/DFxCL/AAespejo/releases/download/./1.0/a.apk"))
    }

    @Test
    fun theAddressesTheAppOpens() {
        assertEquals("https://github.com/DFxCL/AAespejo", GitHubRepo.pageUrl())
        assertEquals("https://github.com/DFxCL/AAespejo/releases", GitHubRepo.releasesPageUrl())
        assertEquals("https://api.github.com/repos/DFxCL/AAespejo/releases?per_page=30", GitHubRepo.releasesApiUrl())
    }
}
