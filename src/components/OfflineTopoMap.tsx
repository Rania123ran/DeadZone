import React, { useRef, useState, useMemo, useEffect } from 'react';
import { View, StyleSheet, TouchableOpacity, Text, Modal, Linking, Alert, ScrollView } from 'react-native';
import { WebView } from 'react-native-webview';
import { Crosshair, Maximize2, Minimize2, RotateCcw } from 'lucide-react-native';
import { Colors } from '../theme/colors';
import { RouteCoordinate, Trip, RouteResource } from '../types';
import { fetchRoadSnappedRoute, readRoadRoute, RouteGeometryResult, TravelMode } from '../services/routingService';
import { GradientSurface } from './GradientSurface';

interface Props {
  trip: Trip;
  connectivity: 'ONLINE' | 'WEAK' | 'OFFLINE';
  onSelectWaypoint: (id: string) => void;
  isFullScreen?: boolean;
  onToggleFullScreen?: () => void;
  cameraMode: 'NAVIGATE' | 'OVERVIEW';
  onToggleCameraMode: (mode: 'NAVIGATE' | 'OVERVIEW') => void;
  targetStopIndex?: number;
  focusCoordinate?: RouteCoordinate | null;
  travelMode: TravelMode;
  onSelectTravelMode: (mode: TravelMode) => void;
}

export const OfflineTopoMap: React.FC<Props> = ({
  trip,
  connectivity,
  onSelectWaypoint,
  isFullScreen,
  onToggleFullScreen,
  cameraMode,
  onToggleCameraMode,
  targetStopIndex = 0,
  focusCoordinate,
  travelMode,
  onSelectTravelMode,
}) => {
  const webViewRef = useRef<WebView>(null);
  const [mapLayer, setMapLayer] = useState<'Topo' | 'Street' | 'Satellite'>('Topo');
  const [headingMode, setHeadingMode] = useState<'Heading Up' | 'North Up' | 'Stage Focus'>('Heading Up');
  const [mapStatus, setMapStatus] = useState<'loading' | 'ready' | 'unavailable' | 'tiles'>('loading');
  const [mapAttempt, setMapAttempt] = useState(0);
  const [roadAttempt, setRoadAttempt] = useState(0);
  const [roadResult, setRoadResult] = useState<{ trip: Trip; route: RouteGeometryResult } | null>(null);
  const [roadLoading, setRoadLoading] = useState(false);
  const road = travelMode === 'car' && roadResult?.trip === trip ? roadResult.route : null;

  useEffect(() => {
    if (travelMode !== 'car' || trip.stops.length < 2) return;
    const controller = new AbortController();
    let active = true;
    let timer: ReturnType<typeof setTimeout> | undefined;
    setRoadLoading(true);
    void (async () => {
      try {
        const cached = await readRoadRoute(trip);
        if (!active) return;
        if (cached) {
          setRoadResult({ trip, route: cached });
          return;
        }
        if (connectivity === 'OFFLINE') return;
        timer = setTimeout(() => controller.abort(), 16000);
        const route = await fetchRoadSnappedRoute(trip, controller.signal);
        if (active) setRoadResult({ trip, route });
      } catch {
        // The map keeps its saved markers while road routing is unavailable.
      } finally {
        if (timer) clearTimeout(timer);
        if (active) setRoadLoading(false);
      }
    })();
    return () => {
      active = false;
      if (timer) clearTimeout(timer);
      controller.abort();
    };
  }, [trip, travelMode, connectivity, roadAttempt]);
  const [previewResource, setPreviewResource] = useState<RouteResource | null>(null);

  const isOffline = connectivity === 'OFFLINE';
  const activeStop = trip.stops[targetStopIndex] || trip.stops[0];
  const nextStop = trip.stops[targetStopIndex + 1] || trip.stops[trip.stops.length - 1];
  const center = focusCoordinate ?? activeStop?.coordinate;
  const activeStage = trip.stages[targetStopIndex] || trip.stages[0];

  const roadJson = JSON.stringify(road?.coordinates ?? []);
  const stopsJson = JSON.stringify(trip.stops).replace(/</g, '\\u003c');
  const resourcesJson = JSON.stringify(trip.resources).replace(/</g, '\\u003c');

  const cycleHeadingMode = () => {
    setHeadingMode((prev) => {
      if (prev === 'Heading Up') return 'North Up';
      if (prev === 'North Up') return 'Stage Focus';
      return 'Heading Up';
    });
  };

  useEffect(() => {
    setMapStatus('loading');
    const timer = setTimeout(() => setMapStatus(previous => previous === 'loading' ? 'unavailable' : previous), 15_000);
    return () => clearTimeout(timer);
  }, [trip, isOffline, cameraMode, mapLayer, targetStopIndex, focusCoordinate, mapAttempt]);

  const htmlContent = `
    <!DOCTYPE html>
    <html>
    <head>
      <meta charset="utf-8" />
      <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
      <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
      <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
      <style>
        body, html { margin: 0; padding: 0; height: 100%; width: 100%; background: #070D16; overflow: hidden; }
        #map {
          height: 100%;
          width: 100%;
          background: #0D1826;
          background-image:
            radial-gradient(circle at 50% 50%, rgba(56, 189, 248, 0.12) 0%, transparent 70%),
            linear-gradient(rgba(255, 255, 255, 0.05) 1px, transparent 1px),
            linear-gradient(90deg, rgba(255, 255, 255, 0.05) 1px, transparent 1px);
          background-size: 100% 100%, 28px 28px, 28px 28px;
          z-index: 1;
        }
        .custom-pin {
          width: 30px;
          height: 30px;
          border-radius: 15px;
          display: flex;
          align-items: center;
          justify-content: center;
          font-weight: 850;
          font-size: 11px;
          color: #070D16;
          border: 2.5px solid #F8FAFC;
          box-shadow: 0 4px 10px rgba(0,0,0,0.7);
        }
        .nav-puck {
          width: 38px;
          height: 38px;
          border-radius: 19px;
          background: #B8F228;
          border: 3px solid #070D16;
          display: flex;
          align-items: center;
          justify-content: center;
          font-size: 16px;
          font-weight: 900;
          color: #070D16;
          box-shadow: 0 0 16px rgba(184, 242, 40, 0.9);
        }
      </style>
    </head>
    <body>
      <div id="map"></div>
      <script>
        var isOffline = ${isOffline};
        (function() {
        var targetLat = ${center?.latitude ?? 0};
        var targetLon = ${center?.longitude ?? 0};
        var isNav = '${cameraMode}' === 'NAVIGATE';

        if (typeof L === 'undefined') {
          window.ReactNativeWebView.postMessage(JSON.stringify({ type: 'MAP_UNAVAILABLE' }));
          return;
        }
        var map = L.map('map', {
          zoomControl: false,
          attributionControl: true
        }).setView([targetLat, targetLon], isNav ? 12 : 9);

        L.TileLayer.Offline = L.TileLayer.extend({
          createTile: function (coords, done) {
            var tile = document.createElement('img');
            L.DomEvent.on(tile, 'load', L.bind(this._tileOnLoad, this, done, tile));
            L.DomEvent.on(tile, 'error', L.bind(this._tileOnError, this, done, tile));

            var url = this.getTileUrl(coords);
            tile.crossOrigin = 'anonymous';

            if ('caches' in window) {
              caches.open('deadzone-map-tiles').then(function(cache) {
                cache.match(url).then(function(response) {
                  if (response) {
                    response.blob().then(function(blob) {
                      tile.src = URL.createObjectURL(blob);
                    });
                  } else {
                    tile.src = url;
                    if (!isOffline && navigator.onLine !== false) {
                      fetch(url, { mode: 'cors' }).then(function(res) {
                        if (res.ok) cache.put(url, res.clone());
                      }).catch(function() {});
                    }
                  }
                }).catch(function() {
                  tile.src = url;
                });
              }).catch(function() {
                tile.src = url;
              });
            } else {
              tile.src = url;
            }

            tile.onerror = function() {
              tile.src = "data:image/gif;base64,R0lGODlhAQABAAD/ACwAAAAAAQABAAACADs=";
            };

            return tile;
          }
        });

        var topoLayer = new L.TileLayer.Offline('https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/{z}/{y}/{x}', {
          maxZoom: 19,
          attribution: 'Esri Topo · OpenStreetMap'
        });
        var streetLayer = new L.TileLayer.Offline('https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/{z}/{y}/{x}', {
          maxZoom: 19,
          attribution: 'Esri Street · OpenStreetMap'
        });
        var satelliteLayer = new L.TileLayer.Offline('https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}', {
          maxZoom: 19,
          attribution: 'Esri Imagery'
        });

        var currentLayer = '${mapLayer}' === 'Topo' ? topoLayer : '${mapLayer}' === 'Street' ? streetLayer : satelliteLayer;
        currentLayer.addTo(map);

        window.recenterMap = function() {
          if (fullBounds && fullBounds.isValid()) {
            map.fitBounds(fullBounds, { padding: [32, 32], maxZoom: 13 });
          } else {
            map.setView([targetLat, targetLon], 12);
          }
        };

        window.updateLayer = function(layerName) {
          map.removeLayer(currentLayer);
          currentLayer = layerName === 'Topo' ? topoLayer : layerName === 'Street' ? streetLayer : satelliteLayer;
          currentLayer.addTo(map);
        };

        var stops = ${stopsJson};
        var resources = ${resourcesJson};

        var allCoords = [];
        stops.forEach(function(s) { if (s && s.coordinate) allCoords.push([s.coordinate.latitude, s.coordinate.longitude]); });
        resources.forEach(function(r) { if (r && r.coordinate) allCoords.push([r.coordinate.latitude, r.coordinate.longitude]); });

        stops.forEach(function(stop, index) {
          var lat = stop.coordinate.latitude;
          var lon = stop.coordinate.longitude;

          var isStart = index === ${targetStopIndex};
          var isOrig = index === 0;
          var isEnd = index === stops.length - 1;

          var bgCol = isOrig ? '#B8F228' : isEnd ? '#38BDF8' : '#10B981';
          var html = '<div class="custom-pin" style="background-color: ' + bgCol + ';">' + (isOrig ? 'S' : isEnd ? 'E' : index) + '</div>';

          if (isStart && isNav) {
            html = '<div class="nav-puck">' + (index + 1) + '</div>';
          }

          var icon = L.divIcon({ className: '', html: html, iconSize: [38, 38], iconAnchor: [19, 19] });

          var marker = L.marker([lat, lon], { icon: icon }).addTo(map);
          marker.on('click', function() {
            window.ReactNativeWebView.postMessage(JSON.stringify({ type: 'SELECT_WAYPOINT', id: stop.id }));
          });
        });

        resources.forEach(function(res) {
          var lat = res.coordinate.latitude;
          var lon = res.coordinate.longitude;
          var isFuel = res.category === 'FUEL';
          var isPhoto = res.category === 'PHOTO';
          var isGhat = res.category === 'GHAT';

          var bgCol = isFuel ? '#F59E0B' : isPhoto ? '#38BDF8' : isGhat ? '#EF4444' : '#A855F7';
          var symbol = isFuel ? 'F' : isPhoto ? 'P' : isGhat ? 'G' : res.category === 'HOTEL' ? 'H' : '+';

          var html = '<div class="custom-pin" style="background-color: ' + bgCol + '; font-size:10px;">' + symbol + '</div>';
          var icon = L.divIcon({ className: '', html: html, iconSize: [28, 28], iconAnchor: [14, 14] });

          var marker = L.marker([lat, lon], { icon: icon }).addTo(map);
          marker.on('click', function() {
            window.ReactNativeWebView.postMessage(JSON.stringify({ type: 'SELECT_RESOURCE', id: res.id }));
          });
        });

        var roadPoints = ${roadJson}.map(function(point) { return [point.latitude, point.longitude]; });
        if (roadPoints.length > 1) {
          L.polyline(roadPoints, { color: '#0B1118', weight: 8, interactive: false }).addTo(map);
          L.polyline(roadPoints, { color: '#C5E86C', weight: 4, interactive: false }).addTo(map);
          allCoords = allCoords.concat(roadPoints);
        }

        var fullBounds = L.latLngBounds(allCoords);
        if (!isNav && fullBounds.isValid()) {
          map.fitBounds(fullBounds, { padding: [32, 32], maxZoom: 13 });
        }
        setTimeout(function() { map.invalidateSize(); }, 200);
        window.ReactNativeWebView.postMessage(JSON.stringify({ type: 'MAP_READY' }));
        })();
      </script>
    </body>
    </html>
  `;

  return (
    <View style={[styles.container, isFullScreen && styles.fullScreenContainer]}>
      {/* Top Map Toolbar: Mode Toggle & Toolbar Buttons */}
      <View style={styles.mapOverlayBar}>
        <View style={styles.modeTogglePill}>
          <TouchableOpacity
            style={[styles.modeBtn, cameraMode === 'NAVIGATE' && styles.modeBtnActive]}
            onPress={() => onToggleCameraMode('NAVIGATE')}
          >
            <Text style={[styles.modeText, cameraMode === 'NAVIGATE' && styles.modeTextActive]}>
              Stage
            </Text>
          </TouchableOpacity>
          <TouchableOpacity
            style={[styles.modeBtn, cameraMode === 'OVERVIEW' && styles.modeBtnActive]}
            onPress={() => onToggleCameraMode('OVERVIEW')}
          >
            <Text style={[styles.modeText, cameraMode === 'OVERVIEW' && styles.modeTextActive]}>
               Overview
            </Text>
          </TouchableOpacity>
        </View>

        <View style={styles.rightGroup}>
          <TouchableOpacity style={styles.toolbarBtn} onPress={cycleHeadingMode} accessibilityLabel="Change stage focus" accessibilityRole="button" activeOpacity={0.8}>
            <RotateCcw size={17} color={Colors.lightText} />
          </TouchableOpacity>

          <TouchableOpacity
            style={styles.toolbarBtn}
            onPress={() => webViewRef.current?.injectJavaScript('window.recenterMap?.(); true;')}
            accessibilityLabel="Center on planned stop"
            accessibilityRole="button"
            activeOpacity={0.8}
          >
            <Crosshair size={18} color={Colors.expeditionLime} />
          </TouchableOpacity>

          {onToggleFullScreen && (
            <TouchableOpacity
              style={[styles.toolbarBtn, isFullScreen && styles.toolbarBtnActive]}
              onPress={onToggleFullScreen} accessibilityRole="button" accessibilityLabel={isFullScreen ? 'Exit full screen' : 'Full-screen map'}
              activeOpacity={0.8}
            >
              {isFullScreen ? <Minimize2 size={18} color={Colors.lightText} /> : <Maximize2 size={18} color={Colors.lightText} />}
            </TouchableOpacity>
          )}
        </View>
      </View>

      {/* Secondary Toolbar: Map Layers + Travel Mode Selector */}
      <View style={styles.secondaryBar}>
        <View style={styles.layerSwitcher}>
          {(['Topo', 'Street', 'Satellite'] as const).map((l) => (
            <TouchableOpacity
              key={l}
              style={[styles.layerBtn, mapLayer === l && styles.layerBtnActive]}
              onPress={() => setMapLayer(l)}
            >
              <Text style={[styles.layerText, mapLayer === l && styles.layerTextActive]}>{l}</Text>
            </TouchableOpacity>
          ))}
        </View>

        <ScrollView horizontal showsHorizontalScrollIndicator={false} style={styles.travelScroll}>
          {(
            [
              { id: 'bike', label: ' Bike' },
              { id: 'car', label: ' Car' },
              { id: 'walk', label: ' Walk' },
            ] as const
          ).map((m) => (
            <TouchableOpacity
              key={m.id}
              style={[styles.travelModePill, travelMode === m.id && styles.travelModePillActive]}
              onPress={() => onSelectTravelMode(m.id)}
            >
              <Text
                style={[
                  styles.travelModeText,
                  travelMode === m.id && styles.travelModeTextActive,
                ]}
              >
                {m.label}
              </Text>
            </TouchableOpacity>
          ))}
        </ScrollView>
      </View>

      {/* Upcoming Corridor HUD Pill in Navigate mode */}
      {cameraMode === 'NAVIGATE' && (
        <View style={styles.hudPillContainer}>
          <View style={styles.hudPill}>
            <Text style={styles.hudPillText} numberOfLines={1}>
              {activeStop?.shortName}{nextStop ? ` → ${nextStop.shortName}` : ''}{activeStage ? ` · ${activeStage.distanceKm} km saved` : ''}
            </Text>
          </View>
        </View>
      )}

      <View style={styles.webviewWrapper}>
        {center ? <WebView
          key={mapAttempt} ref={webViewRef} onError={() => setMapStatus('unavailable')} onRenderProcessGone={() => setMapStatus('unavailable')}
          source={{ html: htmlContent, baseUrl: 'https://openstreetmap.org' }}
          style={styles.webview}
          originWhitelist={['*']}
          scrollEnabled={false}
          javaScriptEnabled={true}
          domStorageEnabled={true}
          userAgent="Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
          onMessage={(event) => {
            try {
              const data = JSON.parse(event.nativeEvent.data);
              if (data.type === 'MAP_READY') setMapStatus(previous => previous === 'tiles' ? previous : 'ready');
              else if (data.type === 'MAP_UNAVAILABLE') setMapStatus('unavailable');
              else if (data.type === 'TILES_UNAVAILABLE') setMapStatus('tiles');
              else if (data.type === 'SELECT_WAYPOINT' && data.id) {
                onSelectWaypoint(data.id);
              } else if (data.type === 'SELECT_RESOURCE' && data.id) {
                const res = trip.resources.find((r) => r.id === data.id);
                if (res && (res.category === 'PHOTO' || res.category === 'GHAT')) {
                  setPreviewResource(res);
                } else if (res) {
                  onSelectWaypoint(res.id);
                }
              }
            } catch {}
          }}
        /> : <Text style={styles.mapMessageText}>No mapped stops for this trip.</Text>}
        {center && <View pointerEvents="box-none" style={styles.mapMessage}>
          <Text style={styles.mapMessageText}>{mapStatus === 'loading' ? 'Loading map…' : mapStatus === 'unavailable' ? 'Map could not initialize.' : isOffline && mapStatus === 'tiles' ? 'Offline · map tiles unavailable' : mapStatus === 'tiles' ? 'Some map tiles could not load.' : road ? 'Road route · ' + road.distanceKm.toFixed(1) + ' km (OSRM)' : trip.stops.length < 2 ? 'Add mapped stops to calculate a road route.' : travelMode !== 'car' ? 'Road routing is available for driving.' : roadLoading ? 'Calculating road route…' : 'Road route unavailable. Saved stops are shown.'}</Text>
          {!isOffline && (mapStatus === 'tiles' || mapStatus === 'unavailable') && <TouchableOpacity accessibilityRole="button" accessibilityLabel="Retry map" onPress={() => { setMapStatus('loading'); setMapAttempt(attempt => attempt + 1); }}><RotateCcw size={19} color={Colors.lightText} /></TouchableOpacity>}
          {!isOffline && mapStatus === 'ready' && travelMode === 'car' && trip.stops.length >= 2 && !road && !roadLoading &&
            <TouchableOpacity accessibilityRole="button" accessibilityLabel="Retry road route" onPress={() => setRoadAttempt(attempt => attempt + 1)}><RotateCcw size={19} color={Colors.lightText} /></TouchableOpacity>}
        </View>}
      </View>

      {/* Street View / Ground Panorama Preview Modal */}
      <Modal visible={previewResource !== null} transparent animationType="fade" onRequestClose={() => setPreviewResource(null)}>
        <TouchableOpacity
          style={styles.modalOverlay}
          activeOpacity={1}
          onPress={() => setPreviewResource(null)}
        >
          {previewResource && (
            <GradientSurface style={styles.previewCard}>
              <Text style={styles.previewIcon}>
                {previewResource.category}
              </Text>
              <Text style={styles.previewTitle}>{previewResource.name}</Text>
              <Text style={styles.previewDesc}>
                {previewResource.description || 'Himalayan mountain pass / scenic viewpoint.'}
              </Text>
              <Text style={styles.previewCoords}>
                Elevation: {previewResource.elevationMeters ?? 'High Altitude'}m • Lat:{' '}
                {previewResource.coordinate.latitude.toFixed(3)}, Lon:{' '}
                {previewResource.coordinate.longitude.toFixed(3)}
              </Text>

              <View style={styles.previewActions}>
                <TouchableOpacity
                  style={styles.previewMapBtn}
                  onPress={() => {
                    const url = `https://www.google.com/maps/search/?api=1&query=${previewResource.coordinate.latitude},${previewResource.coordinate.longitude}`;
                    Linking.openURL(url).catch(() => {
                      Alert.alert('External Maps', 'Unable to open external map link.');
                    });
                  }}
                >
                  <Text style={styles.previewMapText}>Open in external maps</Text>
                </TouchableOpacity>

                <TouchableOpacity
                  style={styles.previewCloseBtn}
                  onPress={() => setPreviewResource(null)}
                >
                  <Text style={styles.previewCloseText}>Close</Text>
                </TouchableOpacity>
              </View>
            </GradientSurface>
          )}
        </TouchableOpacity>
      </Modal>
    </View>
  );
};

const styles = StyleSheet.create({
  mapMessage: { position: 'absolute', left: 8, right: 8, bottom: 24, padding: 8, borderRadius: 8, backgroundColor: Colors.navy900, flexDirection: 'row', alignItems: 'center', gap: 12 },
  mapMessageText: { flex: 1, color: Colors.lightText, padding: 4 },
  container: {
    flex: 1,
    borderRadius: 12,
    overflow: 'hidden',
    borderWidth: 0,
    borderColor: Colors.cardBorder,
    backgroundColor: Colors.navy900,
    marginBottom: 8,
    position: 'relative',
    shadowColor: Colors.expeditionLime,
    shadowOffset: { width: 0, height: 4 },
    shadowOpacity: 0,
    shadowRadius: 8,
    elevation: 4,
  },
  fullScreenContainer: {
    flex: 1,
    height: '100%',
    borderRadius: 0,
    marginBottom: 0,
  },
  webviewWrapper: {
    flex: 1,
    width: '100%',
    height: '100%',
  },
  webview: {
    flex: 1,
    backgroundColor: 'transparent',
  },
  mapOverlayBar: {
    position: 'absolute',
    top: 8,
    left: 8,
    right: 8,
    zIndex: 25,
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    pointerEvents: 'box-none',
  },
  secondaryBar: {
    position: 'absolute',
    top: 46,
    left: 8,
    right: 8,
    zIndex: 24,
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: 'rgba(7, 13, 22, 0.95)',
    borderRadius: 12,
    padding: 3,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
    gap: 6,
  },
  rightGroup: {
    flexDirection: 'row',
    gap: 5,
    alignItems: 'center',
  },
  modeTogglePill: {
    flexDirection: 'row',
    backgroundColor: 'rgba(7, 13, 22, 0.95)',
    borderRadius: 14,
    padding: 2,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  modeBtn: {
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: 12,
  },
  modeBtnActive: {
    backgroundColor: Colors.expeditionLime,
  },
  modeText: {
    fontSize: 10,
    fontWeight: '800',
    color: Colors.slateText,
  },
  modeTextActive: {
    color: Colors.darkText,
    fontWeight: '900',
  },
  layerSwitcher: {
    flexDirection: 'row',
    backgroundColor: Colors.navy900,
    borderRadius: 10,
    padding: 2,
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  layerBtn: {
    paddingHorizontal: 8,
    paddingVertical: 4,
    borderRadius: 8,
  },
  layerBtnActive: {
    backgroundColor: Colors.skyBlue,
  },
  layerText: {
    fontSize: 9,
    fontWeight: '800',
    color: Colors.slateText,
  },
  layerTextActive: {
    color: Colors.darkText,
    fontWeight: '900',
  },
  travelScroll: {
    flex: 1,
    maxHeight: 28,
  },
  travelModePill: {
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 8,
    marginRight: 4,
  },
  travelModePillActive: {
    backgroundColor: Colors.expeditionLimeDark,
    borderWidth: 1,
    borderColor: Colors.expeditionLime,
  },
  travelModeText: {
    fontSize: 9,
    fontWeight: '700',
    color: Colors.slateText,
  },
  travelModeTextActive: {
    color: Colors.expeditionLime,
    fontWeight: '900',
  },
  toolbarBtn: {
    width: 28,
    height: 28,
    borderRadius: 8,
    backgroundColor: 'rgba(7, 13, 22, 0.95)',
    alignItems: 'center',
    justifyContent: 'center',
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  toolbarBtnActive: {
    borderColor: Colors.expeditionLime,
    backgroundColor: Colors.expeditionLimeDark,
  },
  toolbarBtnText: {
    fontSize: 12,
    fontWeight: '900',
    color: Colors.lightText,
  },
  hudPillContainer: {
    position: 'absolute',
    top: 82,
    left: 10,
    right: 10,
    zIndex: 22,
    alignItems: 'center',
    pointerEvents: 'none',
  },
  hudPill: {
    backgroundColor: 'rgba(7, 13, 22, 0.90)',
    paddingHorizontal: 12,
    paddingVertical: 4,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: Colors.expeditionLime,
    shadowColor: Colors.expeditionLime,
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.3,
    shadowRadius: 4,
    elevation: 4,
  },
  hudPillText: {
    fontSize: 10,
    fontWeight: '900',
    color: Colors.expeditionLime,
  },
  modalOverlay: {
    flex: 1,
    backgroundColor: 'rgba(7, 13, 22, 0.88)',
    justifyContent: 'center',
    padding: 24,
  },
  previewCard: {
    backgroundColor: Colors.navy800,
    borderRadius: 24,
    padding: 20,
    borderWidth: 0,
    borderColor: Colors.skyBlue,
    alignItems: 'center',
  },
  previewIcon: {
    fontSize: 36,
    marginBottom: 10,
  },
  previewTitle: {
    fontSize: 18,
    fontWeight: '900',
    color: Colors.lightText,
    marginBottom: 6,
    textAlign: 'center',
  },
  previewDesc: {
    fontSize: 13,
    color: Colors.slateText,
    textAlign: 'center',
    lineHeight: 18,
    marginBottom: 12,
  },
  previewCoords: {
    fontSize: 11,
    color: Colors.skyBlue,
    fontWeight: '700',
    marginBottom: 20,
    textAlign: 'center',
  },
  previewActions: {
    flexDirection: 'row',
    gap: 10,
    width: '100%',
  },
  previewMapBtn: {
    flex: 1.2,
    backgroundColor: Colors.skyBlue,
    paddingVertical: 12,
    borderRadius: 16,
    alignItems: 'center',
  },
  previewMapText: {
    color: Colors.darkText,
    fontSize: 12,
    fontWeight: '900',
  },
  previewCloseBtn: {
    flex: 1,
    backgroundColor: Colors.cardBg,
    paddingVertical: 12,
    borderRadius: 16,
    alignItems: 'center',
    borderWidth: 1,
    borderColor: Colors.cardBorder,
  },
  previewCloseText: {
    color: Colors.lightText,
    fontSize: 12,
    fontWeight: '800',
  },
});
