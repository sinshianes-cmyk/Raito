package eu.kanade.domain.ui.model

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR

enum class SearchSuggestionType(val titleRes: StringResource) {
    GENRES(MR.strings.suggest_genres),
    QUERIES_RECENT(MR.strings.suggest_recent_queries),
    QUERIES_SUGGEST(MR.strings.suggest_queries),
    MANGA(MR.strings.suggest_titles),
    SOURCES(MR.strings.label_sources),
    RECENT_SOURCES(MR.strings.suggest_recent_sources),
    AUTHORS(MR.strings.suggest_authors),
}
