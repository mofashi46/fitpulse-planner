package com.fitpulse.planner

object AppInfo {
    const val VERSION_NAME = "1.4.0"

    // 项目仓库与作者联系方式，用于「关于」「使用必读」与检查更新。
    const val GITHUB_OWNER = "mofashi46"
    const val GITHUB_REPO = "fitpulse-planner"
    const val AUTHOR_EMAIL = "szykwok@foxmail.com"

    val isPlaceholderRepo: Boolean
        get() = GITHUB_OWNER.isBlank() || GITHUB_REPO.isBlank() ||
            GITHUB_OWNER == "your-name" || GITHUB_REPO == "your-repo"

    val githubUrl: String
        get() = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"

    val githubReleasesUrl: String
        get() = "$githubUrl/releases"

    val githubLatestReleaseApi: String
        get() = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
}
