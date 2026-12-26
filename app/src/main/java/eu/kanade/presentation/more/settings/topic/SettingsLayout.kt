package eu.kanade.presentation.more.settings.topic

import android.content.Context
import dev.icerock.moko.resources.StringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.sy.SYMR

/**
 * Where the settings go, and what they are called there.
 *
 * Settings are found by the text that their own screen gives them. One that isn't mentioned here keeps its name and goes
 * to the page of its screen.
 */
class SettingsLayout(context: Context) {

    val placement = SettingsPlacement(
        moves = MOVES.map { move ->
            SettingsMove(move.selector.resolve(context), move.topic, move.section?.let { context.stringResource(it) })
        },
        expert = EXPERT.map { it.resolve(context) },
    )

    private val names: Map<Pair<SettingsSource, String>, Text> = NAMES.associate { name ->
        (name.source to context.stringResource(name.original)) to Text(
            title = context.stringResource(name.title),
            summary = name.summary?.let { context.stringResource(it) },
        )
    }

    private val keywords: Map<String, String> = KEYWORDS.entries
        .associate { (title, words) -> context.stringResource(title) to words }

    /** A clearer name, or null if it already has a good one. */
    fun nameOf(origin: SettingOrigin): Text? = names[origin.source to origin.title]

    fun keywordsOf(origin: SettingOrigin): String = keywords[origin.title].orEmpty()

    data class Text(val title: String, val summary: String?)

    private class Selector(val source: SettingsSource, val group: StringResource?, val titles: List<StringResource>) {
        fun resolve(context: Context) = SettingsSelector(
            source = source,
            group = group?.let { context.stringResource(it) },
            titles = titles.mapTo(mutableSetOf()) { context.stringResource(it) },
        )
    }

    private class Move(val selector: Selector, val topic: SettingsTopic, val section: StringResource?)

    private class Name(
        val source: SettingsSource,
        val original: StringResource,
        val title: StringResource,
        val summary: StringResource? = null,
    )

    companion object {
        private fun SettingsSource.group(title: StringResource) = Selector(this, title, emptyList())

        private fun SettingsSource.items(vararg titles: StringResource) = Selector(this, null, titles.toList())

        private fun Selector.goesTo(topic: SettingsTopic, section: StringResource? = null) = Move(this, topic, section)

        private val MOVES = listOf(
            // Look and feel
            SettingsSource.ADVANCED.items(KMR.strings.preload_library_cover_color)
                .goesTo(SettingsTopic.LOOK, KMR.strings.pref_manga_info),

            // Library
            SettingsSource.ADVANCED
                .items(MR.strings.pref_refresh_library_covers, MR.strings.pref_update_library_manga_titles)
                .goesTo(SettingsTopic.LIBRARY, MR.strings.pref_category_library_update),

            // Reader
            SettingsSource.ADVANCED.items(MR.strings.pref_reset_viewer_flags)
                .goesTo(SettingsTopic.READER_GENERAL, MR.strings.pref_category_reading),
            SettingsSource.READER.items(SYMR.strings.preserve_reading_position, SYMR.strings.auto_webtoon_mode)
                .goesTo(SettingsTopic.READER_GENERAL, MR.strings.pref_category_reading),
            SettingsSource.READER.group(MR.strings.pager_viewer).goesTo(SettingsTopic.READER_PAGED),
            SettingsSource.READER
                .items(SYMR.strings.page_layout, SYMR.strings.invert_double_pages, SYMR.strings.center_margin)
                .goesTo(SettingsTopic.READER_PAGED, KMR.strings.settings_section_double_pages),
            SettingsSource.READER.group(MR.strings.webtoon_viewer).goesTo(SettingsTopic.READER_LONG_STRIP),
            SettingsSource.READER.group(MR.strings.vertical_plus_viewer).goesTo(SettingsTopic.READER_LONG_STRIP),
            SettingsSource.READER
                .items(
                    MR.strings.pref_show_navigation_mode,
                    KMR.strings.pref_viewer_nav_smaller_tap_zone,
                    MR.strings.pref_double_tap_anim_speed,
                )
                .goesTo(SettingsTopic.READER_CONTROLS, KMR.strings.settings_section_tapping),
            SettingsSource.READER.group(MR.strings.pref_reader_navigation)
                .goesTo(SettingsTopic.READER_CONTROLS, KMR.strings.settings_section_volume_keys),
            SettingsSource.READER.group(MR.strings.pref_reader_actions).goesTo(SettingsTopic.READER_CONTROLS),
            SettingsSource.READER
                .items(
                    SYMR.strings.pref_force_horz_seekbar,
                    SYMR.strings.pref_show_vert_seekbar_landscape,
                    SYMR.strings.pref_left_handed_vertical_seekbar,
                    SYMR.strings.reader_bottom_buttons,
                )
                .goesTo(SettingsTopic.READER_CONTROLS, KMR.strings.settings_section_reader_menu),
            SettingsSource.READER.group(SYMR.strings.page_downloading)
                .goesTo(SettingsTopic.READER_PERFORMANCE, KMR.strings.settings_section_loading),
            SettingsSource.READER.items(SYMR.strings.skip_queue_on_retry, SYMR.strings.pref_archive_reader_mode)
                .goesTo(SettingsTopic.READER_PERFORMANCE, KMR.strings.settings_section_loading),
            SettingsSource.ADVANCED.group(MR.strings.pref_category_reader)
                .goesTo(SettingsTopic.READER_PERFORMANCE, KMR.strings.settings_section_images),

            // Downloads
            SettingsSource.ADVANCED.group(MR.strings.pref_category_downloads)
                .goesTo(SettingsTopic.DOWNLOADS, KMR.strings.settings_section_files),
            SettingsSource.ADVANCED.items(MR.strings.pref_disallow_non_ascii_filenames)
                .goesTo(SettingsTopic.DOWNLOADS, KMR.strings.settings_section_files),
            SettingsSource.ADVANCED.group(SYMR.strings.data_saver).goesTo(SettingsTopic.DOWNLOADS),
            SettingsSource.SECURITY
                .items(
                    SYMR.strings.password_protect_downloads,
                    SYMR.strings.encryption_type,
                    SYMR.strings.set_cbz_zip_password,
                    SYMR.strings.delete_cbz_archive_password,
                )
                .goesTo(SettingsTopic.DOWNLOADS, KMR.strings.settings_section_download_password),

            // Sources and extensions
            SettingsSource.ADVANCED.group(MR.strings.label_extensions).goesTo(SettingsTopic.SOURCES),

            // Privacy and security
            SettingsSource.BROWSE.group(MR.strings.pref_category_nsfw_content)
                .goesTo(SettingsTopic.PRIVACY, KMR.strings.settings_section_adult),
            SettingsSource.ADVANCED.items(SYMR.strings.toggle_hentai_features)
                .goesTo(SettingsTopic.PRIVACY, KMR.strings.settings_section_adult),
            SettingsSource.LINKS.items(KMR.strings.pref_app_disguise)
                .goesTo(SettingsTopic.PRIVACY, MR.strings.pref_security),

            // Accounts
            SettingsSource.LINKS.group(KMR.strings.settings_section_source_accounts).goesTo(SettingsTopic.ACCOUNTS),

            // Storage
            SettingsSource.DATA.items(MR.strings.pref_storage_location, MR.strings.pref_storage_location_info)
                .goesTo(SettingsTopic.STORAGE),
            SettingsSource.DATA.group(MR.strings.pref_storage_usage).goesTo(SettingsTopic.STORAGE),
            SettingsSource.ADVANCED.group(MR.strings.label_data)
                .goesTo(SettingsTopic.STORAGE, KMR.strings.settings_section_repair),
            SettingsSource.DOWNLOADS.group(KMR.strings.download_cache_renew_interval)
                .goesTo(SettingsTopic.STORAGE, KMR.strings.settings_section_repair),

            // Notifications and battery
            SettingsSource.ADVANCED.items(MR.strings.pref_manage_notifications)
                .goesTo(SettingsTopic.NOTIFICATIONS, KMR.strings.settings_section_notifications),
            SettingsSource.LINKS.items(KMR.strings.reading_goal_reminder)
                .goesTo(SettingsTopic.NOTIFICATIONS, KMR.strings.settings_section_notifications),
            SettingsSource.LIBRARY
                .items(KMR.strings.pref_new_chapter_summary, KMR.strings.pref_new_chapter_summary_time)
                .goesTo(SettingsTopic.NOTIFICATIONS, KMR.strings.settings_section_notifications),
            SettingsSource.LIBRARY.items(KMR.strings.pref_show_updating_progress_banner)
                .goesTo(SettingsTopic.NOTIFICATIONS, KMR.strings.settings_section_banners),
            SettingsSource.DATA
                .items(
                    KMR.strings.pref_show_restoring_progress_banner,
                    KMR.strings.pref_show_syncing_progress_banner,
                )
                .goesTo(SettingsTopic.NOTIFICATIONS, KMR.strings.settings_section_banners),
            SettingsSource.ADVANCED.group(MR.strings.label_background_activity).goesTo(SettingsTopic.NOTIFICATIONS),
        )

        private val EXPERT = listOf(
            SettingsSource.APPEARANCE.items(
                KMR.strings.pref_panorama_cover,
                KMR.strings.pref_top_align_cover,
                MR.strings.pref_tablet_ui_mode,
                MR.strings.pref_relative_format,
                MR.strings.pref_display_images_description,
            ),
            SettingsSource.APPEARANCE.group(SYMR.strings.pref_category_fork),
            SettingsSource.LIBRARY.items(
                SYMR.strings.library_group_updates,
                MR.strings.pref_library_update_refresh_metadata,
                MR.strings.pref_mark_duplicate_read_chapter_read,
                MR.strings.pref_hide_missing_chapter_indicators,
                KMR.strings.pref_show_empty_categories_search,
                KMR.strings.pref_fetch_manga_metadata_on_add,
                KMR.strings.pref_fetch_manga_chapters_on_add,
                SYMR.strings.pref_tag_sorting,
            ),
            SettingsSource.READER.items(
                MR.strings.pref_double_tap_anim_speed,
                MR.strings.pref_show_reading_mode,
                KMR.strings.pref_viewer_nav_smaller_tap_zone,
                SYMR.strings.pref_force_horz_seekbar,
                SYMR.strings.pref_show_vert_seekbar_landscape,
                SYMR.strings.pref_left_handed_vertical_seekbar,
                MR.strings.pref_cutout_short,
                MR.strings.pref_flash_page,
                MR.strings.pref_flash_duration,
                MR.strings.pref_flash_page_interval,
                MR.strings.pref_flash_with,
                MR.strings.pref_skip_filtered_chapters,
                MR.strings.pref_always_show_chapter_transition,
                MR.strings.pref_read_with_tapping_inverted,
                MR.strings.pref_zoom_start,
                KMR.strings.pref_landscape_zoom_type,
                KMR.strings.pref_paged_disable_zoom_in,
                MR.strings.pref_navigate_pan,
                MR.strings.pref_dual_page_invert,
                MR.strings.pref_page_rotate_invert,
                KMR.strings.pref_smart_scale_long_strip_gap,
                MR.strings.pref_hide_threshold,
                MR.strings.pref_webtoon_disable_zoom_out,
                MR.strings.pref_read_with_volume_keys_inverted,
                MR.strings.pref_create_folder_per_manga,
                SYMR.strings.invert_double_pages,
                SYMR.strings.center_margin,
                SYMR.strings.skip_queue_on_retry,
                SYMR.strings.pref_archive_reader_mode,
            ),
            SettingsSource.READER.group(MR.strings.vertical_plus_viewer),
            SettingsSource.READER.group(SYMR.strings.page_downloading),
            SettingsSource.DOWNLOADS.items(
                MR.strings.pref_download_concurrent_sources,
                KMR.strings.pref_download_concurrent_chapters,
                MR.strings.pref_download_concurrent_pages,
                MR.strings.pref_remove_exclude_categories,
                MR.strings.pref_download_new_unread_chapters_only,
            ),
            SettingsSource.DOWNLOADS.group(KMR.strings.download_cache_renew_interval),
            SettingsSource.TRACKING.items(SYMR.strings.pref_tracker_resolve_using_source_metadata),
            SettingsSource.BROWSE.items(
                KMR.strings.pref_expand_related_mangas,
                KMR.strings.put_related_mangas_in_overflow,
                KMR.strings.pref_show_home_on_related_mangas,
                SYMR.strings.pref_source_source_filtering,
                SYMR.strings.pref_source_navigation,
                SYMR.strings.pref_local_source_hidden_folders,
                SYMR.strings.pref_feed_position,
            ),
            SettingsSource.SECURITY.items(
                SYMR.strings.encryption_type,
                SYMR.strings.action_edit_biometric_lock_times,
                SYMR.strings.biometric_lock_days,
            ),
            SettingsSource.DATA.items(
                SYMR.strings.pref_clear_page_preview_cache,
                SYMR.strings.pref_sync_options,
            ),
            SettingsSource.ADVANCED.items(
                MR.strings.pref_debug_info,
                MR.strings.pref_clear_webview_data,
                MR.strings.pref_user_agent_string,
                MR.strings.pref_reset_user_agent_string,
                KMR.strings.preload_library_cover_color,
                MR.strings.pref_update_library_manga_titles,
                MR.strings.pref_disallow_non_ascii_filenames,
                SYMR.strings.pref_include_chapter_url_hash,
                MR.strings.ext_installer_pref,
                KMR.strings.pref_private_installer_warning,
                SYMR.strings.bandwidth_data_saver_server,
                SYMR.strings.data_saver_ignore_jpeg,
                SYMR.strings.data_saver_ignore_gif,
                SYMR.strings.data_saver_image_format,
                SYMR.strings.data_saver_color_bw,
                SYMR.strings.enable_source_blacklist,
                SYMR.strings.toggle_delegated_sources,
                SYMR.strings.log_level,
                SYMR.strings.encrypt_database,
                SYMR.strings.open_debug_menu,
            ),
            SettingsSource.ADVANCED.group(MR.strings.pref_category_reader),
        )

        private val NAMES = listOf(
            Name(
                SettingsSource.APPEARANCE,
                KMR.strings.pref_custom_color,
                KMR.strings.setting_custom_color,
            ),
            Name(
                SettingsSource.APPEARANCE,
                MR.strings.pref_tablet_ui_mode,
                KMR.strings.setting_tablet_layout,
            ),
            Name(
                SettingsSource.APPEARANCE,
                SYMR.strings.put_recommends_in_overflow,
                KMR.strings.setting_recommendations_in_menu,
            ),
            Name(
                SettingsSource.APPEARANCE,
                SYMR.strings.put_merge_in_overflow,
                KMR.strings.setting_merge_in_menu,
            ),
            Name(
                SettingsSource.APPEARANCE,
                SYMR.strings.pref_previews_row_count,
                KMR.strings.setting_preview_rows,
                KMR.strings.setting_preview_rows_summary,
            ),
            Name(
                SettingsSource.LIBRARY,
                MR.strings.pref_library_update_restriction,
                KMR.strings.setting_update_when,
            ),
            Name(
                SettingsSource.LIBRARY,
                MR.strings.pref_library_update_smart_update,
                KMR.strings.setting_update_skip,
            ),
            Name(
                SettingsSource.LIBRARY,
                MR.strings.categorized_display_settings,
                KMR.strings.setting_sort_per_category,
                KMR.strings.setting_sort_per_category_summary,
            ),
            Name(
                SettingsSource.LIBRARY,
                KMR.strings.pref_show_updating_progress_banner,
                KMR.strings.setting_banner_updating,
            ),
            Name(
                SettingsSource.DATA,
                KMR.strings.pref_show_restoring_progress_banner,
                KMR.strings.setting_banner_restoring,
            ),
            Name(
                SettingsSource.DATA,
                KMR.strings.pref_show_syncing_progress_banner,
                KMR.strings.setting_banner_syncing,
            ),
            Name(
                SettingsSource.READER,
                SYMR.strings.reader_preload_amount,
                KMR.strings.setting_pages_ahead,
            ),
            Name(
                SettingsSource.READER,
                SYMR.strings.download_threads,
                KMR.strings.setting_pages_at_once,
            ),
            Name(
                SettingsSource.READER,
                SYMR.strings.reader_cache_size,
                KMR.strings.setting_page_space,
            ),
            Name(
                SettingsSource.READER,
                SYMR.strings.aggressively_load_pages,
                KMR.strings.setting_whole_chapter,
            ),
            Name(
                SettingsSource.READER,
                SYMR.strings.skip_queue_on_retry,
                KMR.strings.setting_retry_first,
            ),
            Name(
                SettingsSource.READER,
                SYMR.strings.preserve_reading_position,
                KMR.strings.setting_keep_position,
                KMR.strings.setting_keep_position_summary,
            ),
            Name(
                SettingsSource.READER,
                SYMR.strings.auto_webtoon_mode,
                KMR.strings.setting_detect_long_strip,
            ),
            Name(
                SettingsSource.READER,
                SYMR.strings.reader_bottom_buttons,
                KMR.strings.setting_reader_buttons,
            ),
            Name(
                SettingsSource.READER,
                SYMR.strings.center_margin,
                KMR.strings.setting_page_gap,
            ),
            Name(
                SettingsSource.READER,
                SYMR.strings.pref_archive_reader_mode,
                KMR.strings.setting_open_archives,
            ),
            Name(
                SettingsSource.READER,
                MR.strings.pref_read_with_volume_keys,
                KMR.strings.setting_volume_keys,
            ),
            Name(
                SettingsSource.READER,
                MR.strings.pref_skip_dupe_chapters,
                KMR.strings.setting_skip_duplicates,
                KMR.strings.setting_skip_duplicates_summary,
            ),
            Name(
                SettingsSource.READER,
                MR.strings.pref_always_show_chapter_transition,
                KMR.strings.setting_page_between_chapters,
                KMR.strings.setting_page_between_chapters_summary,
            ),
            Name(
                SettingsSource.READER,
                MR.strings.pref_crop_borders,
                KMR.strings.setting_crop_borders,
                KMR.strings.setting_crop_borders_summary,
            ),
            Name(
                SettingsSource.DOWNLOADS,
                MR.strings.save_chapter_as_cbz,
                KMR.strings.setting_one_file,
                KMR.strings.setting_one_file_summary,
            ),
            Name(
                SettingsSource.DOWNLOADS,
                MR.strings.pref_download_concurrent_sources,
                KMR.strings.setting_sources_at_once,
            ),
            Name(
                SettingsSource.DOWNLOADS,
                KMR.strings.pref_download_concurrent_chapters,
                KMR.strings.setting_chapters_at_once,
            ),
            Name(
                SettingsSource.DOWNLOADS,
                MR.strings.pref_download_concurrent_pages,
                KMR.strings.setting_download_pages_at_once,
            ),
            Name(
                SettingsSource.DOWNLOADS,
                KMR.strings.download_cache_renew_interval,
                KMR.strings.setting_check_folder,
            ),
            Name(
                SettingsSource.SECURITY,
                MR.strings.lock_with_biometrics,
                KMR.strings.setting_app_lock,
                KMR.strings.setting_app_lock_summary,
            ),
            Name(
                SettingsSource.SECURITY,
                MR.strings.lock_when_idle,
                KMR.strings.setting_lock_again,
            ),
            Name(
                SettingsSource.SECURITY,
                MR.strings.secure_screen,
                KMR.strings.setting_block_screenshots,
            ),
            Name(
                SettingsSource.SECURITY,
                SYMR.strings.set_cbz_zip_password,
                KMR.strings.setting_download_password,
            ),
            Name(
                SettingsSource.SECURITY,
                SYMR.strings.delete_cbz_archive_password,
                KMR.strings.setting_remove_download_password,
            ),
            Name(
                SettingsSource.ADVANCED,
                MR.strings.pref_invalidate_download_cache,
                KMR.strings.setting_find_downloads,
            ),
            Name(
                SettingsSource.ADVANCED,
                MR.strings.pref_disallow_non_ascii_filenames,
                KMR.strings.setting_plain_file_names,
            ),
            Name(
                SettingsSource.ADVANCED,
                SYMR.strings.pref_include_chapter_url_hash,
                KMR.strings.setting_unique_file_names,
            ),
            Name(
                SettingsSource.ADVANCED,
                MR.strings.pref_clear_cookies,
                KMR.strings.setting_clear_cookies,
                KMR.strings.setting_clear_cookies_summary,
            ),
            Name(
                SettingsSource.ADVANCED,
                MR.strings.ext_installer_pref,
                KMR.strings.setting_extension_installer,
            ),
            Name(
                SettingsSource.ADVANCED,
                MR.strings.pref_onboarding_guide,
                KMR.strings.setting_first_start,
            ),
            Name(
                SettingsSource.ADVANCED,
                SYMR.strings.toggle_hentai_features,
                KMR.strings.setting_e_hentai,
            ),
            Name(
                SettingsSource.ADVANCED,
                KMR.strings.preload_library_cover_color,
                KMR.strings.setting_preload_colors,
                KMR.strings.setting_preload_colors_summary,
            ),
        )

        /** Words that English users may look for, for settings whose name doesn't say it. */
        private val KEYWORDS: Map<StringResource, String> = mapOf(
            MR.strings.pref_app_theme to "dark mode light mode night colors appearance",
            MR.strings.pref_app_language to "translation locale english",
            KMR.strings.pref_home_layout to "tabs navigation bottom bar old design",
            KMR.strings.pref_private_library to
                "fingerprint face biometric password decoy secret vault hidden adult 18 shake lock",
            KMR.strings.pref_app_disguise to "hide secret calculator notes weather launcher",
            MR.strings.lock_with_biometrics to "fingerprint face biometric pin password security",
            MR.strings.secure_screen to "screenshots recent apps hide",
            MR.strings.extensionStores to "repo repository extensions plugins add",
            MR.strings.pref_show_nsfw_source to "adult 18 nsfw hentai porn",
            MR.strings.pref_viewer_type to "right to left webtoon vertical paged direction manga manhwa",
            MR.strings.pref_reader_theme to "black white gray background",
            MR.strings.pref_rotation_type to "landscape portrait lock screen",
            MR.strings.pref_viewer_nav to "taps gestures touch areas",
            MR.strings.pref_storage_location to "folder directory sd card path",
            KMR.strings.free_up_space to "delete read chapters clean storage",
            KMR.strings.pref_drive_backup to "cloud google online",
            KMR.strings.pref_sharper_pages to "quality upscale enhance blurry resolution",
            KMR.strings.pref_panel_by_panel to "guided view zoom frame",
            KMR.strings.pref_recall_story to "previously recap remember last pages",
            SYMR.strings.pref_sync_service to "devices phones tablet google drive cloud",
            MR.strings.pref_backup_interval to "schedule daily weekly",
            KMR.strings.pref_backup_encryption to "password protect",
            MR.strings.pref_disable_battery_optimization to "background stop kill power",
            MR.strings.pref_dns_over_https to "blocked site unblock private dns provider",
            MR.strings.pref_dump_crash_logs to "bug report error problem",
            SYMR.strings.data_saver to "compress mobile data quality",
            MR.strings.connected_to_wifi to "mobile data cellular",
            MR.strings.auto_download_while_reading to "next chapter offline",
            MR.strings.pref_remove_after_read to "automatic clean storage",
            MR.strings.pref_library_update_interval to "new chapters check refresh schedule",
            KMR.strings.reading_goal_reminder to "goal daily streak notification",
            KMR.strings.pref_smart_downloads to "automatic offline unread next chapter",
            KMR.strings.pref_new_chapter_summary to "digest quiet daily notification favorite alert",
            KMR.strings.incognito_tile_add to "private history tile panel",
        )
    }
}
