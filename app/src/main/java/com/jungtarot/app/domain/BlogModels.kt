package com.jungtarot.app.domain

data class Article(
    val slug: String,
    val title: String,
    val excerpt: String,
    val bodyMarkdown: String,
    val conceptTags: List<String>,
    val publishedAt: String?
)
