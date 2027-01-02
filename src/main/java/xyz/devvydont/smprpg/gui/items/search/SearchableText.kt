package xyz.devvydont.smprpg.gui.items.search

/** Anything a search query can be tested against. */
fun interface SearchableText {

    /**
     * Returns the normalized searchable text for the given field.
     *
     * @param field The field to look up.
     * @return The normalized text, or an empty string if nothing is indexed for that field.
     */
    fun textFor(field: SearchField): String
}
