package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Generates portable project.json manifests and ready-to-use GitHub Actions YAML workflows
 * for automated cloud rendering with FFmpeg, Edge-TTS, and YouTube Data API v3.
 */
object AutomationExportHelper {

    fun buildProjectJson(short: ShortProject, channelHandle: String): String {
        val cfg = short.editConfig
        return JSONObject().apply {
            put("schemaVersion", "1.0")
            put("app", "NewsReel Studio")
            put("channelHandle", channelHandle)
            put("title", short.title)
            put("sourceHeadline", short.sourceHeadline)
            put("sourceUrl", short.sourceUrl)
            put("language", short.language)
            put("category", short.category)
            put("durationMs", short.audioDurationMs)
            put("hook", short.hook)
            put("scriptBody", short.scriptBody)
            put("cta", short.cta)
            put("youtubeMetadata", JSONObject().apply {
                put("title", short.youtubeTitle)
                put("description", short.youtubeDescription)
                put("thumbnailHook", short.thumbnailHook)
                put("hashtags", JSONArray(short.hashtags))
            })
            put("brandAndVisuals", JSONObject().apply {
                put("templatePreset", cfg.templatePreset)
                put("layoutStyle", cfg.layoutStyle)
                put("backgroundPreset", short.backgroundPreset)
                put("badgeText", cfg.badgeText)
                put("captionAnimation", cfg.captionAnimation)
                put("sceneMotion", cfg.sceneMotion)
                put("transitionStyle", cfg.transitionStyle)
                put("colorFilter", cfg.colorFilter)
                put("captionAccentColor", cfg.captionAccentColor)
                put("karaokeCaptions", cfg.karaokeCaptions)
                put("showTickerBar", cfg.showTickerBar)
                put("showProgressBar", cfg.showProgressBar)
                put("showWaveform", cfg.showWaveform)
                put("customImageFileName", cfg.customImageFileName)
            })
            put("viewerEngagement", JSONObject().apply {
                put("showViewerQuestion", cfg.showViewerQuestion)
                put("question", cfg.viewerQuestion)
                put("optionA", cfg.viewerOptionA)
                put("optionB", cfg.viewerOptionB)
            })
            put("audioStudio", JSONObject().apply {
                put("musicTrack", cfg.musicTrack)
                put("customMusicFileName", cfg.customMusicFileName)
                put("voiceVolume", cfg.voiceVolume)
                put("musicVolume", cfg.musicVolume)
                put("autoDuckMusic", cfg.autoDuckMusic)
                put("highPassEnabled", cfg.highPassEnabled)
                put("presenceBoostEnabled", cfg.presenceBoostEnabled)
                put("noiseGateLevel", cfg.noiseGateLevel)
                put("fadeInEnabled", cfg.fadeInEnabled)
                put("fadeOutEnabled", cfg.fadeOutEnabled)
                put("playbackSpeed", cfg.playbackSpeed)
            })
            put("captions", JSONArray().apply {
                short.captions.forEach { seg ->
                    put(JSONObject().apply {
                        put("startMs", seg.startMs)
                        put("endMs", seg.endMs)
                        put("text", seg.text)
                        put("accentWord", seg.accentWord)
                    })
                }
            })
            put("youtubeFormats", JSONArray().apply {
                YouTubeFormat.entries.forEach { fmt ->
                    put(JSONObject().apply {
                        put("key", fmt.name)
                        put("ratio", fmt.ratioLabel)
                        put("width", fmt.targetWidth)
                        put("height", fmt.targetHeight)
                    })
                }
            })
        }.toString(2)
    }

    fun writeProjectJsonFile(context: Context, short: ShortProject, channelHandle: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeBase = short.title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(24)
            .ifBlank { "news_short" }
        val file = File(dir, "${safeBase}_project.json")
        file.writeText(buildProjectJson(short, channelHandle))
        return file
    }

    fun buildGitHubActionsYaml(short: ShortProject): String {
        val voiceName = when (short.languageEnum) {
            NewsLanguage.TAMIL, NewsLanguage.BILINGUAL -> "ta-IN-PallaviNeural"
            NewsLanguage.ENGLISH -> "en-IN-NeerjaNeural"
        }
        return """
            name: Daily News Shorts Auto-Render & Upload

            on:
              schedule:
                - cron: '0 2 * * *' # Daily 7:30 AM IST
              workflow_dispatch:

            jobs:
              render-and-publish:
                runs-on: ubuntu-latest
                steps:
                  - uses: actions/checkout@v4

                  - name: Set up Python & FFmpeg
                    uses: actions/setup-python@v5
                    with:
                      python-version: '3.11'

                  - name: Install Edge-TTS, FFmpeg & YouTube API client
                    run: |
                      sudo apt-get update && sudo apt-get install -y ffmpeg fonts-noto-core
                      pip install edge-tts google-api-python-client google-auth-oauthlib

                  - name: Synthesize Tamil/English Voiceover & Subtitles
                    run: |
                      python -c "import json; d=json.load(open('project.json')); open('script.txt','w').write(d['hook']+' '+d['scriptBody']+' '+d['cta'])"
                      edge-tts --voice $voiceName --file script.txt --write-media voice.mp3 --write-subtitles captions.vtt

                  - name: Render 1080x1920 YouTube Shorts MP4
                    run: |
                      ffmpeg -y -f lavfi -i color=c=#0B0F17:s=1080x1920:d=45 \
                        -i voice.mp3 \
                        -vf "subtitles=captions.vtt:force_style='FontName=Noto Sans Tamil,FontSize=20,PrimaryColour=&H00FFB020,Alignment=2'" \
                        -c:v libx264 -pix_fmt yuv420p -c:a aac -shortest short_9x16.mp4

                  - name: Upload via YouTube Data API v3
                    env:
                      YOUTUBE_CLIENT_SECRET: ${'$'}{{ secrets.YOUTUBE_CLIENT_SECRET }}
                      YOUTUBE_REFRESH_TOKEN: ${'$'}{{ secrets.YOUTUBE_REFRESH_TOKEN }}
                    run: python scripts/upload_youtube.py --file short_9x16.mp4 --meta project.json
        """.trimIndent()
    }
}
