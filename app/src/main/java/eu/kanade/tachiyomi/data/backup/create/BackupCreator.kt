package eu.kanade.tachiyomi.data.backup.create

import android.content.Context
import android.net.Uri
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.data.backup.BackupFileValidator
import eu.kanade.tachiyomi.data.backup.create.creators.CategoriesBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.ExtensionStoresBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.FeedBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.MangaBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.PreferenceBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.SavedSearchBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.SourcesBackupCreator
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionStore
import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import eu.kanade.tachiyomi.data.backup.models.BackupSource
import eu.kanade.tachiyomi.data.backup.models.BackupSourcePreferences
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import okio.Buffer
import okio.Sink
import okio.buffer
import okio.gzip
import okio.sink
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.service.BackupEncryption
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.manga.interactor.GetFavorites
import tachiyomi.domain.manga.interactor.GetMergedManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.privatelibrary.service.PrivateLibraryPreferences
import tachiyomi.i18n.MR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale

class BackupCreator(
    private val context: Context,
    private val isAutoBackup: Boolean,

    private val parser: ProtoBuf = Injekt.get(),
    private val getFavorites: GetFavorites = Injekt.get(),
    private val backupPreferences: BackupPreferences = Injekt.get(),
    private val mangaRepository: MangaRepository = Injekt.get(),

    private val categoriesBackupCreator: CategoriesBackupCreator = CategoriesBackupCreator(),
    private val mangaBackupCreator: MangaBackupCreator = MangaBackupCreator(),
    private val preferenceBackupCreator: PreferenceBackupCreator = PreferenceBackupCreator(),
    private val extensionStoresBackupCreator: ExtensionStoresBackupCreator = ExtensionStoresBackupCreator(),
    private val sourcesBackupCreator: SourcesBackupCreator = SourcesBackupCreator(),
    // KMK -->
    private val feedBackupCreator: FeedBackupCreator = FeedBackupCreator(),
    // KMK <--
    // SY -->
    private val savedSearchBackupCreator: SavedSearchBackupCreator = SavedSearchBackupCreator(),
    private val getMergedManga: GetMergedManga = Injekt.get(),
    // SY <--
) {

    // KMK -->
    /**
     * @param onlyPrivate whether to leave out everything that isn't in the private library. Such a backup always is
     * encrypted.
     */
    // KMK <--
    suspend fun backup(
        uri: Uri,
        options: BackupOptions,
        // KMK -->
        onlyPrivate: Boolean = false,
        // KMK <--
    ): String {
        var file: UniFile? = null
        try {
            // KMK -->
            val encryption = Injekt.get<BackupEncryption>()
            check(!onlyPrivate || encryption.isEnabled()) { "A private backup needs a password" }
            // KMK <--
            file = if (isAutoBackup) {
                // Get dir of file and create
                val dir = UniFile.fromUri(context, uri)

                // Delete older backups
                // KMK -->
                val filenameRegex = if (onlyPrivate) PRIVATE_FILENAME_REGEX else FILENAME_REGEX
                // KMK <--
                dir?.listFiles { _, filename ->
                    /* KMK --> */ filenameRegex /* KMK <-- */.matches(filename)
                }
                    .orEmpty()
                    .sortedByDescending { it.name }
                    .drop(MAX_AUTO_BACKUPS - 1)
                    .forEach { it.delete() }

                // Create new file to place backup
                dir?.createFile(getFilename(/* KMK --> */ onlyPrivate /* KMK <-- */))
            } else {
                UniFile.fromUri(context, uri)
            }

            if (file == null || !file.isFile) {
                throw IllegalStateException(context.stringResource(MR.strings.create_backup_file_error))
            }

            val nonFavoriteManga = if (options.readEntries) mangaRepository.getReadMangaNotInLibrary() else emptyList()
            // SY -->
            val mergedManga = getMergedManga.await()
            // SY <--
            // KMK -->
            val privateIds = if (onlyPrivate) Injekt.get<PrivateLibrary>().awaitIds() else null
            // KMK <--
            val backupManga =
                backupMangas(
                    (getFavorites.await() + nonFavoriteManga /* SY --> */ + mergedManga /* SY <-- */)
                        // KMK -->
                        .filter { privateIds == null || it.id in privateIds },
                    // KMK <--
                    options,
                )

            val backup = Backup(
                backupManga = backupManga,
                backupCategories = backupCategories(options),
                backupSources = backupSources(backupManga),
                backupPreferences = backupAppPreferences(options)
                    // KMK -->
                    // The other list tells which titles are in the main library
                    .filter { !onlyPrivate || it.key == PrivateLibraryPreferences.ENTRIES_PREF_KEY },
                // KMK <--
                backupExtensionStores = backupExtensionStores(options),
                backupSourcePreferences = backupSourcePreferences(options),

                // SY -->
                backupSavedSearches = backupSavedSearches(options),
                // SY <--

                // KMK -->
                backupFeeds = backupFeeds(options),
                // KMK <--
            )

            val byteArray = parser.encodeToByteArray(Backup.serializer(), backup)
            if (byteArray.isEmpty()) {
                throw IllegalStateException(context.stringResource(MR.strings.empty_backup_error))
            }

            file.openOutputStream()
                .also {
                    // Force overwrite old file
                    (it as? FileOutputStream)?.channel?.truncate(0)
                }
                // KMK -->
                .use {
                    val compressed = Buffer()
                    (compressed as Sink).gzip().buffer().use { gzip -> gzip.write(byteArray) }
                    val data = encryption.encryptIfEnabled(compressed.readByteArray())
                    // The password may have been turned off in the meantime
                    check(!onlyPrivate || BackupEncryption.isEncrypted(data)) { "A private backup needs a password" }
                    it.write(data)
                }
            // KMK <--
            val fileUri = file.uri

            // Make sure it's a valid backup file
            BackupFileValidator(context).validate(fileUri)

            if (isAutoBackup /* KMK --> */ && !onlyPrivate /* KMK <-- */) {
                backupPreferences.lastAutoBackupTimestamp.set(Instant.now().toEpochMilli())
            }

            return fileUri.toString()
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            file?.delete()
            throw e
        }
    }

    suspend fun backupCategories(options: BackupOptions): List<BackupCategory> {
        if (!options.categories) return emptyList()

        return categoriesBackupCreator()
    }

    suspend fun backupMangas(mangas: List<Manga>, options: BackupOptions): List<BackupManga> {
        if (!options.libraryEntries) return emptyList()

        return mangaBackupCreator(mangas, options)
    }

    fun backupSources(mangas: List<BackupManga>): List<BackupSource> {
        return sourcesBackupCreator(mangas)
    }

    internal fun backupAppPreferences(options: BackupOptions): List<BackupPreference> {
        // KMK -->
        if (!options.appSettings) {
            // The entries need these lists with them, or a restore would put the private ones in the main library
            if (!options.libraryEntries) return emptyList()
            return preferenceBackupCreator.createApp(includePrivatePreferences = false)
                .filter {
                    it.key == PrivateLibraryPreferences.ENTRIES_PREF_KEY ||
                        it.key == PrivateLibraryPreferences.KEPT_PUBLIC_PREF_KEY
                }
        }
        // KMK <--

        return preferenceBackupCreator.createApp(includePrivatePreferences = options.privateSettings)
    }

    internal suspend fun backupExtensionStores(options: BackupOptions): List<BackupExtensionStore> {
        if (!options.extensionStores) return emptyList()

        return extensionStoresBackupCreator()
    }

    fun backupSourcePreferences(options: BackupOptions): List<BackupSourcePreferences> {
        if (!options.sourceSettings) return emptyList()

        return preferenceBackupCreator.createSource(includePrivatePreferences = options.privateSettings)
    }

    // SY -->
    suspend fun backupSavedSearches(options: BackupOptions): List<BackupSavedSearch> {
        if (!options.savedSearchesFeeds) return emptyList()

        return savedSearchBackupCreator()
    }
    // SY <--

    // KMK -->
    /**
     * Backup global Popular/Latest feeds
     */
    suspend fun backupFeeds(options: BackupOptions): List<BackupFeed> {
        if (!options.savedSearchesFeeds) return emptyList()

        return feedBackupCreator()
    }
    // KMK <--

    companion object {
        private const val MAX_AUTO_BACKUPS: Int = 4
        private val FILENAME_REGEX = """${BuildConfig.APPLICATION_ID}_\d{4}-\d{2}-\d{2}_\d{2}-\d{2}.tachibk""".toRegex()

        // KMK -->
        private val PRIVATE_FILENAME_REGEX =
            """${BuildConfig.APPLICATION_ID}_p_\d{4}-\d{2}-\d{2}_\d{2}-\d{2}.tachibk""".toRegex()

        val PRIVATE_BACKUP_OPTIONS = BackupOptions(
            appSettings = false,
            extensionStores = false,
            sourceSettings = false,
            savedSearchesFeeds = false,
        )
        // KMK <--

        fun getFilename(/* KMK --> */ onlyPrivate: Boolean = false /* KMK <-- */): String {
            val date = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.ENGLISH).format(Date())
            // KMK -->
            if (onlyPrivate) return "${BuildConfig.APPLICATION_ID}_p_$date.tachibk"
            // KMK <--
            return "${BuildConfig.APPLICATION_ID}_$date.tachibk"
        }
    }
}
