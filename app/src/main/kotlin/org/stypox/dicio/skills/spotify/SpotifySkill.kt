package org.stypox.dicio.skills.spotify

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import android.util.Log
import org.dicio.skill.context.SkillContext
import org.dicio.skill.skill.SkillInfo
import org.dicio.skill.skill.SkillOutput
import org.dicio.skill.standard.StandardRecognizerData
import org.dicio.skill.standard.StandardRecognizerSkill
import org.stypox.dicio.R
import org.stypox.dicio.io.graphical.HeadlineSpeechSkillOutput
import org.stypox.dicio.sentences.Sentences.Spotify
import org.stypox.dicio.util.getString

class SpotifySkill(
    correspondingSkillInfo: SkillInfo,
    data: StandardRecognizerData<Spotify>,
) : StandardRecognizerSkill<Spotify>(correspondingSkillInfo, data) {

    private enum class Kind { ANY, ARTIST, ALBUM, SONG, PLAYLIST, GENRE }

    override suspend fun generateOutput(ctx: SkillContext, inputData: Spotify): SkillOutput {
        val (kind, rawQuery) = when (inputData) {
            is Spotify.General -> Pair(Kind.ANY, inputData.query)
            is Spotify.Artist -> Pair(Kind.ARTIST, inputData.query)
            is Spotify.Album -> Pair(Kind.ALBUM, inputData.query)
            is Spotify.Song -> Pair(Kind.SONG, inputData.query)
            is Spotify.Playlist -> Pair(Kind.PLAYLIST, inputData.query)
            is Spotify.Genre -> Pair(Kind.GENRE, inputData.query)
        }
        val query = rawQuery?.trim()?.trim('.', ',', '!', '?')?.trim()
        if (query.isNullOrEmpty()) {
            return Message(ctx.getString(R.string.skill_spotify_failed))
        }

        val speech = when (playFromSearch(ctx.android, kind, query)) {
            Result.STARTED -> ctx.getString(R.string.skill_spotify_playing, query)
            Result.NOT_INSTALLED -> ctx.getString(R.string.skill_spotify_not_installed)
            Result.FAILED -> ctx.getString(R.string.skill_spotify_failed)
        }
        return Message(speech)
    }

    private enum class Result { STARTED, NOT_INSTALLED, FAILED }

    /**
     * Uses Android's standard "play from search" request, telling Spotify which kind of item
     * was asked for, so that it can start playing it.
     */
    private fun playFromSearch(context: Context, kind: Kind, query: String): Result {
        val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
            .setPackage(SPOTIFY_PACKAGE)
            .putExtra(SearchManager.QUERY, query)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        when (kind) {
            Kind.ANY -> intent.putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            Kind.ARTIST -> intent
                .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, MediaStore.Audio.Artists.ENTRY_CONTENT_TYPE)
                .putExtra(MediaStore.EXTRA_MEDIA_ARTIST, query)
            Kind.ALBUM -> intent
                .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, MediaStore.Audio.Albums.ENTRY_CONTENT_TYPE)
                .putExtra(MediaStore.EXTRA_MEDIA_ALBUM, query)
            Kind.SONG -> intent
                .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, MediaStore.Audio.Media.ENTRY_CONTENT_TYPE)
                .putExtra(MediaStore.EXTRA_MEDIA_TITLE, query)
            Kind.PLAYLIST -> intent
                .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, MediaStore.Audio.Playlists.ENTRY_CONTENT_TYPE)
                .putExtra(MediaStore.EXTRA_MEDIA_PLAYLIST, query)
            Kind.GENRE -> intent
                .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, MediaStore.Audio.Genres.ENTRY_CONTENT_TYPE)
                .putExtra(MediaStore.EXTRA_MEDIA_GENRE, query)
        }

        if (intent.resolveActivity(context.packageManager) == null) {
            return Result.NOT_INSTALLED
        }
        return try {
            context.startActivity(intent)
            Result.STARTED
        } catch (e: Exception) {
            Log.e(TAG, "Could not start Spotify", e)
            Result.FAILED
        }
    }

    class Message(private val speech: String) : HeadlineSpeechSkillOutput {
        override fun getSpeechOutput(ctx: SkillContext): String = speech
    }

    companion object {
        private val TAG = SpotifySkill::class.simpleName
        const val SPOTIFY_PACKAGE = "com.spotify.music"
    }
}
