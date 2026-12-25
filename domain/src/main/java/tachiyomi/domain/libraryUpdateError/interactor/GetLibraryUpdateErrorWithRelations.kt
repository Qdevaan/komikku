package tachiyomi.domain.libraryUpdateError.interactor

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import tachiyomi.domain.libraryUpdateError.model.LibraryUpdateErrorWithRelations
import tachiyomi.domain.libraryUpdateError.repository.LibraryUpdateErrorWithRelationsRepository
import tachiyomi.domain.privatelibrary.service.PrivateLibrary

class GetLibraryUpdateErrorWithRelations(
    private val libraryUpdateErrorWithRelationsRepository: LibraryUpdateErrorWithRelationsRepository,
    private val privateLibrary: PrivateLibrary,
) {

    fun subscribeAll(): Flow<List<LibraryUpdateErrorWithRelations>> {
        return libraryUpdateErrorWithRelationsRepository.subscribeAll()
            .combine(privateLibrary.subscribeHiddenIds()) { errors, hiddenIds ->
                errors.filterNot { it.mangaId in hiddenIds }
            }
    }
}
