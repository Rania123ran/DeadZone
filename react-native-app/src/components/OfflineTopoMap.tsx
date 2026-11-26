import React, { useRef, useState, useMemo, useEffect } from 'react';
import { View, StyleSheet, TouchableOpacity, Text, Modal, Linking, Alert, ScrollView } from 'react-native';
import { WebView } from 'react-native-webview';
import { Colors } from '../theme/colors';
import { Trip, RouteResource } from '../types';
import { TravelMode, fetchRoadSnappedRoute, RouteGeometryResult } from '../services/routingService';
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
  travelMode,
  onSelectTravelMode,
}) => {
  const webViewRef = useRef<WebView>(null);
  const [mapLayer, setMapLayer] = useState<'Topo' | 'Street' | 'Satellite'>('Topo');
  const [headingMode, setHeadingMode] = useState<'Heading Up' | 'North Up' | 'Stage Focus'>('Heading Up');
  const [routeGeometry, setRouteGeometry] = useState<RouteGeometryResult | null>(null);
  const [previewResource, setPreviewResource] = useState<RouteResource | null>(null);

  const isOffline = connectivity === 'OFFLINE';
  const activeStop = trip.stops[targetStopIndex] || trip.stops[0];
  const nextStop = trip.stops[targetStopIndex + 1] || trip.stops[trip.stops.length - 1];
  const activeStage = trip.stages[targetStopIndex] || trip.stages[0];

  useEffect(() => {
    let isMounted = true;
    fetchRoadSnappedRoute(trip, travelMode).then((res) => {
      if (isMounted) setRouteGeometry(res);
    });
    return () => {
      isMounted = false;
    };
  }, [trip, travelMode]);

  const stopsJson = JSON.stringify(trip.stops);
  const resourcesJson = JSON.stringify(trip.resources);
  const routeCoordsJson = JSON.stringify(routeGeometry?.coordinates || trip.stops.map(s => s.coordinate));

  const cycleHeadingMode = () => {
    setHeadingMode((prev) => {
      if (prev === 'Heading Up') return 'North Up';
      if (prev === 'North Up') return 'Stage Focus';
      return 'Heading Up';
    });
  };

  useEffect(() => {
    const s = activeStop;
    if (s && webViewRef.current) {
      // Small delay ensures WebView is ready when switching modes or rendering
      setTimeout(() => {
        const script = cameraMode === 'NAVIGATE'
          ? `map.setView([${s.coordinate.latitude} - 0.02, ${s.coordinate.longitude}], 12); true;`
          : `if (typeof polylineInner !== 'undefined' && polylineInner) { map.fitBounds(polylineInner.getBounds(), { padding: [36, 36] }); } true;`;
        webViewRef.current?.injectJavaScript(script);
      }, 100);
    }
  }, [targetStopIndex, cameraMode, activeStop]);

  // Inject layer change without full reload
  useEffect(() => {
    if (webViewRef.current) {
      webViewRef.current.injectJavaScript(`
        if (typeof updateLayer !== 'undefined') {
          updateLayer('${mapLayer}');
        }
        true;
      `);
    }
  }, [mapLayer]);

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
        #map { height: 100%; width: 100%; background: #070D16; z-index: 1; }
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
        var targetLat = ${activeStop.coordinate.latitude};
        var targetLon = ${activeStop.coordinate.longitude};
        var isNav = '${cameraMode}' === 'NAVIGATE';

        var map = L.map('map', {
          zoomControl: false,
          attributionControl: false
        }).setView([targetLat - (isNav ? 0.02 : 0), targetLon], isNav ? 12 : 9);

        var topoLayer = L.tileLayer('https://{s}.tile.opentopomap.org/{z}/{x}/{y}.png', { maxZoom: 17, subdomains: 'abc' });
        var streetLayer = L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', { maxZoom: 19 });
        var satelliteLayer = L.tileLayer('https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}', { maxZoom: 19 });

        var currentLayer = '${mapLayer}' === 'Topo' ? topoLayer : '${mapLayer}' === 'Street' ? streetLayer : satelliteLayer;

        var fallbackLayer = L.gridLayer.canvas({
          async delegate(tilePoint, done) {
            var canvas = document.createElement('canvas');
            canvas.width = 256;
            canvas.height = 256;
            var ctx = canvas.getContext('2d');
            ctx.fillStyle = '#0C1524';
            ctx.fillRect(0, 0, 256, 256);
            ctx.strokeStyle = '#1E2D45';
            ctx.strokeRect(0, 0, 256, 256);
            ctx.fillStyle = '#94A3B8';
            ctx.font = '11px sans-serif';
            ctx.fillText('Vault Tile (' + tilePoint.z + '/' + tilePoint.x + '/' + tilePoint.y + ')', 15, 30);
            done(null, canvas);
          }
        });

        if (!isOffline) {
          currentLayer.addTo(map);
        } else {
          fallbackLayer.addTo(map);
        }

        window.updateLayer = function(layerName) {
          if (isOffline) return;
          map.removeLayer(currentLayer);
          currentLayer = layerName === 'Topo' ? topoLayer : layerName === 'Street' ? streetLayer : satelliteLayer;
          currentLayer.addTo(map);
        };

        var stops = ${stopsJson};
        var resources = ${resourcesJson};
        var routeCoords = ${routeCoordsJson};
        var latlngs = routeCoords.map(function(c) { return [c.latitude, c.longitude]; });
        var polylineCasing, polylineInner;

        stops.forEach(function(stop, index) {
          var lat = stop.coordinate.latitude;
          var lon = stop.coordinate.longitude;

          var isStart = index === ${targetStopIndex};
          var isOrig = index === 0;
          var isEnd = index === stops.length - 1;

          var bgCol = isOrig ? '#B8F228' : isEnd ? '#38BDF8' : '#10B981';
          var html = '<div class="custom-pin" style="background-color: ' + bgCol + ';">' + (isOrig ? 'S' : isEnd ? 'E' : index) + '</div>';

          if (isStart && isNav) {
            html = '<div class="nav-puck">▲</div>';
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
          var symbol = isFuel ? '⛽' : isPhoto ? '📸' : isGhat ? '⛰️' : '➕';

          var html = '<div class="custom-pin" style="background-color: ' + bgCol + '; font-size:10px;">' + symbol + '</div>';
          var icon = L.divIcon({ className: '', html: html, iconSize: [28, 28], iconAnchor: [14, 14] });

          var marker = L.marker([lat, lon], { icon: icon }).addTo(map);
          marker.on('click', function() {
            window.ReactNativeWebView.postMessage(JSON.stringify({ type: 'SELECT_RESOURCE', id: res.id }));
          });
        });

        if (latlngs.length > 0) {
          polylineCasing = L.polyline(latlngs, { color: '#070D16', weight: 8, opacity: 0.95 }).addTo(map);
          polylineInner = L.polyline(latlngs, { color: '#B8F228', weight: 4, opacity: 1.0 }).addTo(map);

          if (!isNav) {
            map.fitBounds(polylineInner.getBounds(), { padding: [36, 36] });
          }
        }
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
              🧭 Navigate
            </Text>
          </TouchableOpacity>
          <TouchableOpacity
            style={[styles.modeBtn, cameraMode === 'OVERVIEW' && styles.modeBtnActive]}
            onPress={() => onToggleCameraMode('OVERVIEW')}
          >
            <Text style={[styles.modeText, cameraMode === 'OVERVIEW' && styles.modeTextActive]}>
              🗺️ Overview
            </Text>
          </TouchableOpacity>
        </View>

        <View style={styles.rightGroup}>
          <TouchableOpacity style={styles.toolbarBtn} onPress={cycleHeadingMode} activeOpacity={0.8}>
            <Text style={styles.toolbarBtnText}>↻</Text>
          </TouchableOpacity>

          <TouchableOpacity
            style={styles.toolbarBtn}
            onPress={() => {
              const s = activeStop;
              webViewRef.current?.injectJavaScript(`
                map.setView([${s.coordinate.latitude} - 0.02, ${s.coordinate.longitude}], 12);
                true;
              `);
            }}
            activeOpacity={0.8}
          >
            <Text style={[styles.toolbarBtnText, { color: Colors.expeditionLime }]}>▲N</Text>
          </TouchableOpacity>

          {onToggleFullScreen && (
            <TouchableOpacity
              style={[styles.toolbarBtn, isFullScreen && styles.toolbarBtnActive]}
              onPress={onToggleFullScreen}
              activeOpacity={0.8}
            >
              <Text style={styles.toolbarBtnText}>{isFullScreen ? '✕' : '⛶'}</Text>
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
              { id: 'bike', label: '🏍️ Bike' },
              { id: 'car', label: '🚙 Car' },
              { id: 'walk', label: '🥾 Walk' },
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
              {activeStop.shortName} → {nextStop?.shortName} • {activeStage?.distanceKm ?? 71} km • Next Fuel: Tandi (110 km)
            </Text>
          </View>
        </View>
      )}

      <View style={styles.webviewWrapper}>
        <WebView
          ref={webViewRef}
          source={{ html: htmlContent, baseUrl: 'https://openstreetmap.org' }}
          style={styles.webview}
          originWhitelist={['*']}
          scrollEnabled={false}
          javaScriptEnabled={true}
          domStorageEnabled={true}
          onMessage={(event) => {
            try {
              const data = JSON.parse(event.nativeEvent.data);
              if (data.type === 'SELECT_WAYPOINT' && data.id) {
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
        />
      </View>

      {/* Street View / Ground Panorama Preview Modal */}
      <Modal visible={previewResource !== null} transparent animationType="fade">
        <TouchableOpacity
          style={styles.modalOverlay}
          activeOpacity={1}
          onPress={() => setPreviewResource(null)}
        >
          {previewResource && (
            <GradientSurface style={styles.previewCard}>
              <Text style={styles.previewIcon}>
                {previewResource.category === 'PHOTO' ? '📸' : '⛰️'}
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
                  <Text style={styles.previewMapText}>Open in External Maps ↗</Text>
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
  container: {
    flex: 1,
    borderRadius: 20,
    overflow: 'hidden',
    borderWidth: 1.5,
    borderColor: Colors.cardBorder,
    backgroundColor: Colors.navy900,
    marginBottom: 8,
    position: 'relative',
    shadowColor: Colors.expeditionLime,
    shadowOffset: { width: 0, height: 4 },
    shadowOpacity: 0.15,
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
    borderWidth: 1.5,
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
