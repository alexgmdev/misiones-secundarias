package com.groovycow.misionessecundarias.ui.missions

import android.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.groovycow.misionessecundarias.domain.model.Mission
import com.groovycow.misionessecundarias.domain.util.GeoPoint
import com.groovycow.misionessecundarias.ui.theme.PixelButton
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.PixelTitleStyle
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

@Composable
fun MissionMapScreen(
    missions: List<Mission>,
    onMissionClick: (Mission) -> Unit,
    modifier: Modifier = Modifier,
) {
    val missionsById = remember(missions) { missions.associateBy(Mission::id) }
    val features = remember(missions) { missionMapFeatures(missions) }
    val camera = remember { CameraPosition.Builder().target(LatLng(3.4516, -76.5320)).zoom(12.0).build() }

    MissionMapSurface(features, camera, modifier) { id ->
        missionsById[id]?.let(onMissionClick)
    }
}

@Composable
internal fun MeetingPointMap(
    point: GeoPoint,
    modifier: Modifier = Modifier,
) {
    val features =
        remember(point) {
            FeatureCollection.fromFeatures(
                listOf(Feature.fromGeometry(Point.fromLngLat(point.longitude, point.latitude))),
            )
        }
    val camera =
        remember(point) {
            CameraPosition.Builder().target(LatLng(point.latitude, point.longitude)).zoom(17.0).build()
        }

    MissionMapSurface(features, camera, modifier)
}

@Composable
private fun MissionMapSurface(
    features: FeatureCollection,
    camera: CameraPosition,
    modifier: Modifier,
    onMarkerClick: ((String) -> Unit)? = null,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val selectedMarkerCallback = rememberUpdatedState(onMarkerClick)
    val initialCamera = rememberUpdatedState(camera)

    val mapView = remember { mutableStateOf<MapView?>(null) }
    val mapLibreMap = remember { mutableStateOf<MapLibreMap?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> mapView.value?.onStart()
                    Lifecycle.Event.ON_RESUME -> mapView.value?.onResume()
                    Lifecycle.Event.ON_PAUSE -> mapView.value?.onPause()
                    Lifecycle.Event.ON_STOP -> mapView.value?.onStop()
                    Lifecycle.Event.ON_DESTROY -> {
                        mapView.value?.onDestroy()
                        mapView.value = null
                        mapLibreMap.value = null
                    }
                    else -> {}
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(features, mapLibreMap.value) {
        mapLibreMap.value?.style?.getSourceAs<GeoJsonSource>(MISSION_SOURCE)?.setGeoJson(features)
    }
    LaunchedEffect(camera, mapLibreMap.value) {
        mapLibreMap.value?.cameraPosition = camera
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView<MapView>(
            factory = { context ->
                MapView(context).apply {
                    mapView.value = this
                    onCreate(null) // Inicializa el renderizador nativo
                    getMapAsync { map ->
                        if (mapView.value !== this) return@getMapAsync
                        map.setStyle("https://tiles.openfreemap.org/styles/liberty") { style ->
                            if (mapView.value !== this) return@setStyle
                            style.addMissionLayers()
                            map.bindMissionSelection(selectedMarkerCallback)
                            map.cameraPosition = initialCamera.value
                            mapLibreMap.value = map
                        }
                    }
                }
            },
            modifier = Modifier.matchParentSize(),
            onRelease = { view ->
                if (mapView.value === view) {
                    val lifecycleState = lifecycleOwner.lifecycle.currentState
                    if (lifecycleState.isAtLeast(Lifecycle.State.RESUMED)) view.onPause()
                    if (lifecycleState.isAtLeast(Lifecycle.State.STARTED)) view.onStop()
                    view.onDestroy()
                    mapView.value = null
                    mapLibreMap.value = null
                }
            },
        )
        MapZoomControls(mapLibreMap, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
    }
}

@Composable
private fun MapZoomControls(
    map: State<MapLibreMap?>,
    modifier: Modifier = Modifier,
) {
    if (map.value == null) return

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MapZoomButton(symbol = "+", label = "Aumentar zoom") {
            map.value?.moveCamera(CameraUpdateFactory.zoomBy(1.0))
        }
        MapZoomButton(symbol = "−", label = "Disminuir zoom") {
            map.value?.moveCamera(CameraUpdateFactory.zoomBy(-1.0))
        }
    }
}

@Composable
private fun MapZoomButton(
    symbol: String,
    label: String,
    onClick: () -> Unit,
) {
    PixelButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = label }) {
        Text(
            text = symbol,
            style = PixelTitleStyle,
            color = PixelColors.Edge,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

private const val MISSION_SOURCE = "mission-points"
private const val MISSION_POINT_LAYER = "individual-missions"
private const val MISSION_CLUSTER_LAYER = "mission-clusters"
private const val MISSION_CLUSTER_COUNT = "mission-cluster-count"
private const val MISSION_ID_PROPERTY = "mission_id"
private const val POINT_COUNT_PROPERTY = "point_count"
private const val CLUSTER_MAX_ZOOM = 17

private fun Style.addMissionLayers() {
    val options = GeoJsonOptions().withCluster(true).withClusterRadius(44).withClusterMaxZoom(CLUSTER_MAX_ZOOM)
    addSource(GeoJsonSource(MISSION_SOURCE, FeatureCollection.fromFeatures(emptyList<Feature>()), options))
    val clustered = Expression.has(POINT_COUNT_PROPERTY)
    addLayer(
        CircleLayer(MISSION_CLUSTER_LAYER, MISSION_SOURCE)
            .withFilter(clustered)
            .withProperties(
                circleRadius(18f),
                circleColor(Color.rgb(34, 89, 116)),
                circleStrokeWidth(2f),
                circleStrokeColor(Color.WHITE),
            ),
    )
    addLayer(
        SymbolLayer(MISSION_CLUSTER_COUNT, MISSION_SOURCE)
            .withFilter(clustered)
            .withProperties(
                textField(Expression.toString(Expression.get(POINT_COUNT_PROPERTY))),
                textSize(12f),
                textColor(Color.WHITE),
            ),
    )
    addLayer(
        CircleLayer(MISSION_POINT_LAYER, MISSION_SOURCE)
            .withFilter(Expression.not(clustered))
            .withProperties(circleRadius(8f), circleColor(Color.rgb(224, 69, 63)), circleStrokeWidth(2f), circleStrokeColor(Color.WHITE)),
    )
}

private fun MapLibreMap.bindMissionSelection(callback: State<((String) -> Unit)?>) {
    addOnMapClickListener { location ->
        callback.value?.let { onMissionMapClick(location, it) } ?: false
    }
}

private fun MapLibreMap.onMissionMapClick(
    location: LatLng,
    onMissionClick: (String) -> Unit,
): Boolean {
    val screenPoint = projection.toScreenLocation(location)
    val cluster = queryRenderedFeatures(screenPoint, MISSION_CLUSTER_LAYER).firstOrNull()
    val center = cluster?.geometry() as? Point
    if (center != null) {
        val zoom = (cameraPosition.zoom + 2).coerceAtMost(maxZoomLevel)
        animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(center.latitude(), center.longitude()), zoom))
        return true
    }

    val mission = queryRenderedFeatures(screenPoint, MISSION_POINT_LAYER).firstOrNull()
    mission?.let { onMissionClick(it.getStringProperty(MISSION_ID_PROPERTY)) }
    return mission != null
}

internal fun missionMapFeatures(missions: List<Mission>): FeatureCollection =
    FeatureCollection.fromFeatures(
        missions.mapNotNull { mission ->
            val point = parseWktPoint(mission.location) ?: return@mapNotNull null
            Feature.fromGeometry(point).apply {
                addStringProperty(MISSION_ID_PROPERTY, mission.id)
            }
        },
    )

private fun parseWktPoint(wkt: String?): Point? {
    val regex =
        Regex(
            """POINT\s*(?:ZM|Z|M)?\s*\(\s*(-?\d+(?:\.\d+)?)\s+(-?\d+(?:\.\d+)?)(?:\s+-?\d+(?:\.\d+)?)?\s*\)""",
            RegexOption.IGNORE_CASE,
        )

    return wkt
        ?.takeIf { it.isNotBlank() }
        ?.let { value ->
            regex.find(value)?.destructured?.let { (lonText, latText) ->
                val longitude = lonText.toDoubleOrNull()
                val latitude = latText.toDoubleOrNull()

                latitude
                    ?.takeIf { it in -90.0..90.0 }
                    ?.let { validLatitude ->
                        longitude
                            ?.takeIf { it in -180.0..180.0 }
                            ?.let { validLongitude ->
                                Point.fromLngLat(validLongitude, validLatitude)
                            }
                    }
            }
        }
}
