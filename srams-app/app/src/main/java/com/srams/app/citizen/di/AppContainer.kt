package com.srams.app.citizen.di

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import coil.ImageLoader
import com.srams.app.BuildConfig
import com.srams.app.citizen.data.api.CitizenAuthApi
import com.srams.app.citizen.data.api.CitizenComplaintApi
import com.srams.app.citizen.data.api.CitizenNotificationApi
import com.srams.app.citizen.data.api.LocationApi
import com.srams.app.citizen.data.local.ReportDraftStore
import com.srams.app.citizen.data.repo.CitizenAuthRepository
import com.srams.app.citizen.data.repo.CitizenComplaintRepository
import com.srams.app.citizen.data.repo.CitizenNotificationRepository
import com.srams.app.citizen.data.repo.LocationRepository
import com.srams.app.citizen.location.DeviceLocationProvider
import com.srams.app.citizen.ui.screens.auth.CitizenLoginViewModel
import com.srams.app.citizen.ui.screens.auth.CitizenRegisterViewModel
import com.srams.app.citizen.ui.screens.complaints.CitizenComplaintDetailViewModel
import com.srams.app.citizen.ui.screens.complaints.CitizenComplaintsViewModel
import com.srams.app.citizen.ui.screens.department.DepartmentViewModel
import com.srams.app.citizen.ui.screens.home.CitizenHomeViewModel
import com.srams.app.citizen.ui.screens.notifications.CitizenNotificationsViewModel
import com.srams.app.citizen.ui.screens.profile.CitizenProfileViewModel
import com.srams.app.citizen.ui.screens.report.ReportFormViewModel
import com.srams.app.citizen.ui.screens.report.ReportPhotosViewModel
import com.srams.app.citizen.util.ImageProcessor
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Manual dependency container (no Hilt, per AGENTS.md Section 6).
 */
object AppContainer {
    private val json: Json = Json {
        ignoreUnknownKeys = true
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    private val locationApi: LocationApi by lazy {
        retrofit.create(LocationApi::class.java)
    }

    val locationRepository: LocationRepository by lazy {
        LocationRepository(api = locationApi, json = json)
    }

    private class InMemoryCookieJar : CookieJar {
        private val store = ConcurrentHashMap<String, MutableMap<String, Cookie>>()

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val hostCookies = store.getOrPut(url.host) { ConcurrentHashMap() }
            for (cookie in cookies) {
                val key = "${cookie.name}|${cookie.path}"
                if (cookie.expiresAt < System.currentTimeMillis()) {
                    hostCookies.remove(key)
                } else {
                    hostCookies[key] = cookie
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val hostCookies = store[url.host] ?: return emptyList()
            val now = System.currentTimeMillis()
            val valid = mutableListOf<Cookie>()
            val expiredKeys = mutableListOf<String>()
            for ((key, cookie) in hostCookies) {
                if (cookie.expiresAt < now) {
                    expiredKeys.add(key)
                } else if (cookie.matches(url)) {
                    valid.add(cookie)
                }
            }
            expiredKeys.forEach { hostCookies.remove(it) }
            return valid
        }

        fun clear() {
            store.clear()
        }
    }

    /**
     * Dedicated in-memory cookie jar & OkHttpClient for citizen auth/session calls only,
     * isolated from engineer sessions.
     */
    private val citizenCookieJar = InMemoryCookieJar()

    private val citizenOkHttpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(citizenCookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val citizenRetrofit: Retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(citizenOkHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    private val citizenAuthApi: CitizenAuthApi by lazy {
        citizenRetrofit.create(CitizenAuthApi::class.java)
    }

    private val citizenComplaintApi: CitizenComplaintApi by lazy {
        citizenRetrofit.create(CitizenComplaintApi::class.java)
    }

    private val citizenNotificationApi: CitizenNotificationApi by lazy {
        citizenRetrofit.create(CitizenNotificationApi::class.java)
    }

    val citizenAuthRepository: CitizenAuthRepository by lazy {
        CitizenAuthRepository(
            api = citizenAuthApi,
            json = json,
            clearCookies = { citizenCookieJar.clear() }
        )
    }

    val citizenComplaintRepository: CitizenComplaintRepository by lazy {
        CitizenComplaintRepository(
            api = citizenComplaintApi,
            authRepository = citizenAuthRepository,
            json = json
        )
    }

    val citizenNotificationRepository: CitizenNotificationRepository by lazy {
        CitizenNotificationRepository(
            api = citizenNotificationApi,
            authRepository = citizenAuthRepository,
            json = json
        )
    }

    @Volatile
    private var cachedCitizenImageLoader: ImageLoader? = null

    fun citizenImageLoader(context: Context): ImageLoader {
        return cachedCitizenImageLoader ?: synchronized(this) {
            cachedCitizenImageLoader ?: ImageLoader.Builder(context.applicationContext)
                .okHttpClient(citizenOkHttpClient)
                .build()
                .also { cachedCitizenImageLoader = it }
        }
    }

    val citizenHomeViewModelFactory: ViewModelProvider.Factory =
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CitizenHomeViewModel(citizenAuthRepository, citizenComplaintRepository) as T
            }
        }

    val citizenComplaintsViewModelFactory: ViewModelProvider.Factory =
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CitizenComplaintsViewModel(citizenComplaintRepository) as T
            }
        }

    val citizenNotificationsViewModelFactory: ViewModelProvider.Factory =
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CitizenNotificationsViewModel(citizenNotificationRepository) as T
            }
        }

    fun citizenComplaintDetailViewModelFactory(reportId: String): ViewModelProvider.Factory =
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CitizenComplaintDetailViewModel(reportId, citizenComplaintRepository) as T
            }
        }

    val citizenLoginViewModelFactory: ViewModelProvider.Factory =
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CitizenLoginViewModel(citizenAuthRepository) as T
            }
        }

    val citizenRegisterViewModelFactory: ViewModelProvider.Factory =
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CitizenRegisterViewModel(citizenAuthRepository) as T
            }
        }

    val citizenProfileViewModelFactory: ViewModelProvider.Factory =
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CitizenProfileViewModel(citizenAuthRepository) as T
            }
        }

    val departmentViewModelFactory: ViewModelProvider.Factory =
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DepartmentViewModel(locationRepository) as T
            }
        }

    fun reportPhotosViewModelFactory(context: Context): ViewModelProvider.Factory {
        val appContext = context.applicationContext
        val draftStore = ReportDraftStore(appContext)
        val processor = ImageProcessor(appContext)
        return object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ReportPhotosViewModel(draftStore, processor) as T
            }
        }
    }

    fun reportFormViewModelFactory(context: Context): ViewModelProvider.Factory {
        val appContext = context.applicationContext
        val draftStore = ReportDraftStore(appContext)
        val locationProvider = DeviceLocationProvider(appContext)
        return object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ReportFormViewModel(draftStore, locationProvider) as T
            }
        }
    }
}
