package mx.youteachtk.epsonrasimulator

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import java.io.File
import mx.youteachtk.epsonrasimulator.project.persistence.ExecutorPersistenceExecution
import mx.youteachtk.epsonrasimulator.project.persistence.ProjectPersistenceCoordinator
import mx.youteachtk.epsonrasimulator.project.persistence.android.AndroidActiveProjectRecordStore
import mx.youteachtk.epsonrasimulator.project.persistence.android.AndroidDocumentTreeGateway
import mx.youteachtk.epsonrasimulator.project.persistence.android.AndroidProjectSlotStoreFactory
import mx.youteachtk.epsonrasimulator.runtime.AppRuntimeFactory
import mx.youteachtk.epsonrasimulator.ui.AppExperienceRoot

class MainActivity : ComponentActivity() {
    private val session: AppSessionViewModel by viewModels {
        val app = applicationContext
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(AppSessionViewModel::class.java))
                val bundle = AppRuntimeFactory.createDefault(mountSchoolGripper = true)
                val handler = Handler(Looper.getMainLooper())
                val execution = ExecutorPersistenceExecution { block -> handler.post { block() } }
                val coordinator = ProjectPersistenceCoordinator(
                    projectRuntime = bundle.projectRuntime,
                    runtime = bundle.runtime,
                    activeRecordStore = AndroidActiveProjectRecordStore(File(app.filesDir, "persistence")),
                    slotStores = AndroidProjectSlotStoreFactory(File(app.filesDir, "projects")),
                    documentGateway = AndroidDocumentTreeGateway(app.contentResolver),
                    execution = execution
                )
                @Suppress("UNCHECKED_CAST")
                val preservedVariables = mx.youteachtk.epsonrasimulator.runtime.data.FilePreservedVariableRepository(
                    File(app.filesDir, "epson-preserved")
                )
                return AppSessionViewModel(bundle, coordinator, preservedVariables, mx.youteachtk.epsonrasimulator.epson.protocol.EpsonSavedPointRepository(java.io.File(application.filesDir,"epson-saved-points"))) as T
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = mx.youteachtk.epsonrasimulator.ui.TrainerColors) {
                Surface(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    AppExperienceRoot(session = session)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        session.setForeground(true)
    }

    override fun onStop() {
        session.setForeground(false)
        super.onStop()
    }
}
