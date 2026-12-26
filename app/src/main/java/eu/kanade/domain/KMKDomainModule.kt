package eu.kanade.domain

import android.app.Application
import eu.kanade.domain.extension.interactor.RefreshExtensionStores
import eu.kanade.domain.privatelibrary.interactor.MakePrivateAutomatically
import eu.kanade.tachiyomi.data.backup.drive.DriveBackupClient
import eu.kanade.tachiyomi.data.backup.drive.GoogleDriveAuth
import eu.kanade.tachiyomi.data.download.PrivateDownloadHider
import eu.kanade.tachiyomi.data.suggestion.RelatedSuggestions
import eu.kanade.tachiyomi.data.translate.PageTranslator
import eu.kanade.tachiyomi.network.NetworkHelper
import mihon.domain.source.interactor.UpdateMangaFromRemote
import tachiyomi.data.libraryUpdateError.LibraryUpdateErrorRepositoryImpl
import tachiyomi.data.libraryUpdateError.LibraryUpdateErrorWithRelationsRepositoryImpl
import tachiyomi.data.libraryUpdateErrorMessage.LibraryUpdateErrorMessageRepositoryImpl
import tachiyomi.data.privatelibrary.PrivateEntryRepositoryImpl
import tachiyomi.domain.backup.service.BackupEncryption
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.history.interactor.GetContinueReading
import tachiyomi.domain.library.service.NewChapterAlerts
import tachiyomi.domain.libraryUpdateError.interactor.DeleteLibraryUpdateErrors
import tachiyomi.domain.libraryUpdateError.interactor.GetLibraryUpdateErrorWithRelations
import tachiyomi.domain.libraryUpdateError.interactor.GetLibraryUpdateErrors
import tachiyomi.domain.libraryUpdateError.interactor.InsertLibraryUpdateErrors
import tachiyomi.domain.libraryUpdateError.repository.LibraryUpdateErrorRepository
import tachiyomi.domain.libraryUpdateError.repository.LibraryUpdateErrorWithRelationsRepository
import tachiyomi.domain.libraryUpdateErrorMessage.interactor.DeleteLibraryUpdateErrorMessages
import tachiyomi.domain.libraryUpdateErrorMessage.interactor.GetLibraryUpdateErrorMessages
import tachiyomi.domain.libraryUpdateErrorMessage.interactor.InsertLibraryUpdateErrorMessages
import tachiyomi.domain.libraryUpdateErrorMessage.repository.LibraryUpdateErrorMessageRepository
import tachiyomi.domain.mood.interactor.PickTitles
import tachiyomi.domain.pagemark.service.PageMarks
import tachiyomi.domain.privatelibrary.repository.PrivateEntryRepository
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.privatelibrary.service.PrivateLibraryLock
import tachiyomi.domain.rating.service.TitleRatings
import tachiyomi.domain.readinggoal.service.ReadingGoal
import tachiyomi.domain.readnext.service.ReadNextList
import tachiyomi.domain.suggestion.interactor.GetSuggestions
import uy.kohesive.injekt.api.InjektModule
import uy.kohesive.injekt.api.InjektRegistrar
import uy.kohesive.injekt.api.addFactory
import uy.kohesive.injekt.api.addSingletonFactory
import uy.kohesive.injekt.api.get

class KMKDomainModule : InjektModule {

    override fun InjektRegistrar.registerInjectables() {
        addSingletonFactory<LibraryUpdateErrorWithRelationsRepository> {
            LibraryUpdateErrorWithRelationsRepositoryImpl(get())
        }
        addFactory { GetLibraryUpdateErrorWithRelations(get(), get()) }

        addSingletonFactory<LibraryUpdateErrorMessageRepository> { LibraryUpdateErrorMessageRepositoryImpl(get()) }
        addFactory { GetLibraryUpdateErrorMessages(get()) }
        addFactory { DeleteLibraryUpdateErrorMessages(get()) }
        addFactory { InsertLibraryUpdateErrorMessages(get()) }

        addSingletonFactory<LibraryUpdateErrorRepository> { LibraryUpdateErrorRepositoryImpl(get()) }
        addFactory { GetLibraryUpdateErrors(get()) }
        addFactory { DeleteLibraryUpdateErrors(get()) }
        addFactory { InsertLibraryUpdateErrors(get()) }

        addFactory { RefreshExtensionStores(get(), get()) }

        addSingletonFactory<PrivateEntryRepository> { PrivateEntryRepositoryImpl(get()) }
        addSingletonFactory { PrivateLibraryLock(get()) }
        addSingletonFactory { BackupEncryption(get<BackupPreferences>()) }
        addSingletonFactory { GoogleDriveAuth(get<Application>()) }
        addSingletonFactory { PageTranslator(get<Application>()) }
        addSingletonFactory {
            DriveBackupClient(DriveBackupClient.createHttpClient(get<NetworkHelper>().client), get<GoogleDriveAuth>())
        }
        addSingletonFactory { ReadingGoal(get()) }
        addFactory { GetContinueReading(get(), get(), get(), get(), get()) }
        addSingletonFactory { PrivateLibrary(get(), get(), get()) }
        addSingletonFactory { ReadNextList(get(), get(), get()) }
        addSingletonFactory { PageMarks(get(), get(), get(), get()) }
        addSingletonFactory { NewChapterAlerts(get()) }
        addSingletonFactory { TitleRatings(get(), get()) }
        addFactory { GetSuggestions(get(), get(), get()) }
        addFactory { PickTitles(get(), get(), get()) }
        addSingletonFactory { RelatedSuggestions(get(), get(), get(), get(), get(), get(), get(), get()) }
        addSingletonFactory { PrivateDownloadHider(get(), get(), get(), get(), get(), get()) }
        addFactory {
            MakePrivateAutomatically(
                get(),
                get(),
                get(),
                get(),
                get(),
                // Not a parameter, because it needs this class itself
                fetchDetails = { manga -> get<UpdateMangaFromRemote>()(manga = manga, fetchDetails = true) },
            )
        }
    }
}
