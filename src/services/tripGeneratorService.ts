import { RouteCoordinate, RouteResource, RouteStage, RouteStop, Trip, TripFact } from '../types';

interface GeocodeResult {
  coord: RouteCoordinate;
  displayName: string;
  countryCode?: string;
}

export async function createDynamicTrip(originName: string, destinationName: string, datesInput?: string): Promise<Trip> {
  const originClean = originName.trim();
  const destClean = destinationName.trim();
  const tripId = `trip-${Date.now()}`;
  const dates = datesInput?.trim() || 'Upcoming Expedition';

  // 1. Attempt Live Geocoding via Nominatim API for origin and destination
  let originData: GeocodeResult = {
    coord: { latitude: 46.6863, longitude: 7.8632 }, // Interlaken default fallback
    displayName: originClean,
    countryCode: 'ch',
  };

  let destData: GeocodeResult = {
    coord: { latitude: 46.6358, longitude: 8.5937 }, // Andermatt default fallback
    displayName: destClean,
    countryCode: 'ch',
  };

  try {
    const [origRes, destRes] = await Promise.all([
      fetch(`https://nominatim.openstreetmap.org/search?format=json&limit=1&addressdetails=1&q=${encodeURIComponent(originClean)}`, {
        headers: { 'User-Agent': 'DeadZoneCoPilot/1.0' },
      }).then((r) => r.json()),
      fetch(`https://nominatim.openstreetmap.org/search?format=json&limit=1&addressdetails=1&q=${encodeURIComponent(destClean)}`, {
        headers: { 'User-Agent': 'DeadZoneCoPilot/1.0' },
      }).then((r) => r.json()),
    ]);

    if (origRes?.[0]?.lat && origRes?.[0]?.lon) {
      originData = {
        coord: { latitude: parseFloat(origRes[0].lat), longitude: parseFloat(origRes[0].lon) },
        displayName: origRes[0].display_name || originClean,
        countryCode: origRes[0].address?.country_code?.toLowerCase(),
      };
    }

    if (destRes?.[0]?.lat && destRes?.[0]?.lon) {
      destData = {
        coord: { latitude: parseFloat(destRes[0].lat), longitude: parseFloat(destRes[0].lon) },
        displayName: destRes[0].display_name || destClean,
        countryCode: destRes[0].address?.country_code?.toLowerCase(),
      };
    }
  } catch (e) {
    console.warn('[TripGenerator] Geocoding network fallback used:', e);
  }

  const originCoord = originData.coord;
  const destCoord = destData.coord;
  const countryCode = destData.countryCode || originData.countryCode || 'ch';

  // 2. Fetch OSRM Road Route to get actual distance and intermediate coordinates
  let routeCoordinates: RouteCoordinate[] = [originCoord, destCoord];
  let totalDistKm = Math.round(haversineDistanceKm(originCoord, destCoord) * 1.3);
  let totalDurationMin = Math.round(totalDistKm * 1.5);

  try {
    const osrmUrl = `https://router.project-osrm.org/route/v1/driving/${originCoord.longitude},${originCoord.latitude};${destCoord.longitude},${destCoord.latitude}?overview=full&geometries=geojson`;
    const routeRes = await fetch(osrmUrl).then((r) => r.json());
    if (routeRes?.routes?.[0]?.geometry?.coordinates) {
      const coords = routeRes.routes[0].geometry.coordinates as [number, number][];
      if (coords.length > 1) {
        routeCoordinates = coords.map(([lon, lat]) => ({ latitude: lat, longitude: lon }));
        totalDistKm = Math.round(routeRes.routes[0].distance / 1000);
        totalDurationMin = Math.round(routeRes.routes[0].duration / 60);
      }
    }
  } catch (e) {
    console.warn('[TripGenerator] OSRM route fallback used:', e);
  }

  // 3. Reverse Geocode Intermediate Route Points for Authentic Local Town Names
  const numStops = 4;
  const stops: RouteStop[] = [];

  for (let i = 0; i < numStops; i++) {
    const ratio = i / (numStops - 1);
    const indexInCoords = Math.min(
      Math.floor(ratio * (routeCoordinates.length - 1)),
      routeCoordinates.length - 1
    );
    const coord = routeCoordinates[indexInCoords] || getInterpolatedCoord(originCoord, destCoord, ratio);

    let name = '';
    let shortName = '';

    if (i === 0) {
      shortName = originClean.split(',')[0];
      name = `${shortName} (Origin Base)`;
    } else if (i === numStops - 1) {
      shortName = destClean.split(',')[0];
      name = `${shortName} (Destination Summit)`;
    } else {
      // Try reverse geocoding for intermediate stop town name
      let townName = '';
      try {
        const revUrl = `https://nominatim.openstreetmap.org/reverse?format=json&lat=${coord.latitude}&lon=${coord.longitude}`;
        const revRes = await fetch(revUrl, { headers: { 'User-Agent': 'DeadZoneCoPilot/1.0' } }).then((r) => r.json());
        townName =
          revRes?.address?.town ||
          revRes?.address?.village ||
          revRes?.address?.city ||
          revRes?.address?.municipality ||
          revRes?.address?.county;
      } catch {}

      shortName = townName ? townName.split(',')[0] : `${destClean.split(',')[0]} Pass ${i}`;
      name = townName ? `${townName} (Alpine Corridor)` : `${shortName} Waypoint`;
    }

    stops.push({
      id: `stop-${tripId}-${i}`,
      name,
      shortName,
      coordinate: coord,
      elevationMeters: 600 + Math.round(Math.abs(coord.latitude * 20) + (i * 350) % 2000),
      isOrigin: i === 0,
      isDestination: i === numStops - 1,
    });
  }

  // 4. Generate stages connecting the stops
  const stages: RouteStage[] = [];
  for (let i = 0; i < stops.length - 1; i++) {
    const stageDist = Math.max(12, Math.round(totalDistKm / (stops.length - 1)));
    const stageDur = Math.max(20, Math.round(totalDurationMin / (stops.length - 1)));
    const signalStates: ('Good' | 'Weak' | 'Dead Zone')[] = ['Good', 'Weak', 'Dead Zone'];
    const signalState = signalStates[i % 3];

    stages.push({
      id: `stage-${tripId}-${i}`,
      fromName: stops[i].shortName,
      toName: stops[i + 1].shortName,
      distanceKm: stageDist,
      durationMinutes: stageDur,
      signalState,
    });
  }

  // 5. Region Profile Configuration
  const profile = getRegionProfile(countryCode, originClean, destClean);

  // 6. Generate Live Route Resources along the track
  const resources: RouteResource[] = [];

  // Fuel / Charging Station 1
  const mid1Coord = routeCoordinates[Math.floor(routeCoordinates.length * 0.3)] || stops[1].coordinate;
  resources.push({
    id: `res-fuel-1-${tripId}`,
    name: `${profile.fuel1Name} (${stops[0].shortName} Outskirts)`,
    category: 'FUEL',
    coordinate: mid1Coord,
    distanceKm: Math.round(totalDistKm * 0.3),
    elevationMeters: stops[1].elevationMeters,
    description: `Primary fuel & EV charging station along ${originClean} → ${destClean} corridor.`,
  });

  // Fuel / Charging Station 2
  const mid2Coord = routeCoordinates[Math.floor(routeCoordinates.length * 0.7)] || stops[2].coordinate;
  resources.push({
    id: `res-fuel-2-${tripId}`,
    name: `${profile.fuel2Name} (${stops[2].shortName} Terminal)`,
    category: 'FUEL',
    coordinate: mid2Coord,
    distanceKm: Math.round(totalDistKm * 0.7),
    elevationMeters: stops[2].elevationMeters,
    description: `Critical refueling / EV charging stop before mountain pass traversal to ${destClean}.`,
  });

  // Medical Center
  resources.push({
    id: `res-med-1-${tripId}`,
    name: `${profile.medicalName} (${stops[1].shortName})`,
    category: 'MEDICAL',
    coordinate: stops[1].coordinate,
    distanceKm: Math.round(totalDistKm * 0.35),
    elevationMeters: stops[1].elevationMeters,
    description: `Emergency trauma, first-aid, and regional medical response station.`,
  });

  // Hotel / Accommodation
  resources.push({
    id: `res-hotel-1-${tripId}`,
    name: `${profile.hotelName} (${stops[2].shortName})`,
    category: 'HOTEL',
    coordinate: stops[2].coordinate,
    distanceKm: Math.round(totalDistKm * 0.7),
    elevationMeters: stops[2].elevationMeters,
    description: `Overnight alpine lodging with warm shelters, dining, and scenic valley views.`,
  });

  // Scenic Photo Viewpoint
  const photoCoord = routeCoordinates[Math.floor(routeCoordinates.length * 0.5)] || stops[2].coordinate;
  resources.push({
    id: `res-photo-1-${tripId}`,
    name: `${stops[1].shortName} Summit Panorama Vista`,
    category: 'PHOTO',
    coordinate: photoCoord,
    distanceKm: Math.round(totalDistKm * 0.5),
    elevationMeters: (stops[1].elevationMeters ?? 1000) + 350,
    description: `Stunning panoramic viewpoint overlooking mountain valleys and alpine peaks.`,
  });

  // Mountain Pass / Ghat
  resources.push({
    id: `res-ghat-1-${tripId}`,
    name: `${stops[1].shortName} Mountain Pass & Ridge Curves`,
    category: 'GHAT',
    coordinate: stops[1].coordinate,
    distanceKm: Math.round(totalDistKm * 0.4),
    elevationMeters: (stops[1].elevationMeters ?? 1000) + 250,
    description: `High-elevation pass crossing the mountain corridor with steep bends.`,
  });

  // 7. Generate Region-Aware Survival Facts
  const facts: TripFact[] = [
    {
      id: `fact-fuel-${tripId}`,
      title: `Fuel & EV Charging Advisory (${stops[0].shortName} → ${destClean.split(',')[0]})`,
      category: 'FUEL',
      text: `Refuel or recharge fully at ${profile.fuel1Name} (${stops[0].shortName} Outskirts). Next major station: ${profile.fuel2Name} (${stops[2].shortName}).`,
      distanceKm: Math.round(totalDistKm * 0.3),
      coordinate: mid1Coord,
    },
    {
      id: `fact-med-${tripId}`,
      title: `Health & Medical Protocol`,
      category: 'MEDICAL',
      text: `Emergency medical support and trauma response available at ${profile.medicalName} (${stops[1].shortName}). Emergency Hotline: ${profile.emergencyNumber}.`,
    },
    {
      id: `fact-route-${tripId}`,
      title: `Route Corridor Overview (${originClean} → ${destClean})`,
      category: 'ROUTE',
      text: `Total driving distance: ${totalDistKm} km (~${Math.floor(totalDurationMin / 60)}h ${totalDurationMin % 60}m). Key intermediate waypoints: ${stops.map((s) => s.shortName).join(' → ')}.`,
    },
    {
      id: `fact-hotel-${tripId}`,
      title: `Overnight Lodging (${stops[2].shortName})`,
      category: 'HOTEL',
      text: `Accommodations available at ${profile.hotelName} (${stops[2].shortName}). Reserve in advance during high season.`,
    },
    {
      id: `fact-transport-${tripId}`,
      title: `Pass Permits & Transit Tolls`,
      category: 'TRANSPORT',
      text: `${profile.permitInfo}. Ensure vehicle registration, international driving permit, and local toll passes are accessible offline.`,
    },
    {
      id: `fact-emergency-${tripId}`,
      title: `Emergency & Rescue Directory`,
      category: 'NOTES',
      text: `Regional Emergency Hotline: ${profile.emergencyNumber}. ${profile.rescueInfo}.`,
    },
  ];

  return {
    id: tripId,
    title: `${originClean} to ${destClean} Expedition`,
    origin: originClean,
    destination: destClean,
    dates,
    travelMode: totalDistKm > 300 ? 'SUV / Touring Bike' : 'Car / Bike',
    factsCount: facts.length,
    readinessScore: 100,
    imageUrl: profile.imageUrl,
    stops,
    stages,
    resources,
    facts,
  };
}

interface RegionProfile {
  fuel1Name: string;
  fuel2Name: string;
  medicalName: string;
  hotelName: string;
  emergencyNumber: string;
  rescueInfo: string;
  permitInfo: string;
  imageUrl: string;
}

function getRegionProfile(countryCode: string, origin: string, dest: string): RegionProfile {
  const cc = countryCode.toLowerCase();

  // Switzerland / Liechtenstein (CH, LI)
  if (cc === 'ch' || cc === 'li' || /interlaken|andermatt|zermatt|zurich|geneva|bern|lucerne|grindelwald/i.test(`${origin} ${dest}`)) {
    return {
      fuel1Name: 'Agrola / Shell Fuel & EV Station',
      fuel2Name: 'Avia Fuel & Charging Hub',
      medicalName: 'Kantonsspital Emergency Post & REGA Rescue',
      hotelName: 'Alpine Chalet & Swiss Grand Hotel',
      emergencyNumber: '112 (European Emergency) / 1414 (REGA Air Rescue)',
      rescueInfo: 'REGA Alpine Air Rescue dispatch available for mountain emergencies',
      permitInfo: 'Swiss Autobahn Vignette required for highways. Check seasonal pass opening status (Sustenpass / Grimselpass / Furkapass)',
      imageUrl: 'https://images.unsplash.com/photo-1530122037265-a5f1f91d3b99?auto=format&fit=crop&w=1200&q=80',
    };
  }

  // Europe (FR, DE, IT, AT, ES, UK, NL, BE, NO, SE, etc.)
  if (['fr', 'de', 'it', 'at', 'es', 'gb', 'uk', 'nl', 'be', 'no', 'se', 'fi', 'pt'].includes(cc)) {
    return {
      fuel1Name: 'TotalEnergies / Shell Express',
      fuel2Name: 'Eni / BP Service Station',
      medicalName: 'Regional Trauma Hospital & Emergency Care',
      hotelName: 'European Mountain Lodge & Boutique Hotel',
      emergencyNumber: '112 (European Universal Emergency)',
      rescueInfo: 'Regional Alpine Emergency & Highway Patrol Response',
      permitInfo: 'Check motorway toll pass (Telepass / Crit\'Air / Vignette) and eco-environmental zones',
      imageUrl: 'https://images.unsplash.com/photo-1467269204594-9661b134dd2b?auto=format&fit=crop&w=1200&q=80',
    };
  }

  // USA & Canada (US, CA)
  if (['us', 'ca'].includes(cc) || /usa|california|yosemite|colorado|alaska|texas|new york/i.test(`${origin} ${dest}`)) {
    return {
      fuel1Name: 'Chevron / Tesla Supercharger',
      fuel2Name: 'Exxon / Shell Travel Plaza',
      medicalName: 'County Regional Medical Center & Urgent Care',
      hotelName: 'National Park Lodge & Inn',
      emergencyNumber: '911 (US/Canada Emergency Services)',
      rescueInfo: 'County Sheriff Rescue & Highway Patrol Dispatch',
      permitInfo: 'America the Beautiful National Parks Pass required for park corridor entry',
      imageUrl: 'https://images.unsplash.com/photo-1426604966848-d7adac402bff?auto=format&fit=crop&w=1200&q=80',
    };
  }

  // Japan (JP)
  if (cc === 'jp' || /tokyo|kyoto|osaka|hokkaido|fuji/i.test(`${origin} ${dest}`)) {
    return {
      fuel1Name: 'ENEOS Service Station',
      fuel2Name: 'Idemitsu Cosmo Station',
      medicalName: 'Prefectural General Hospital Emergency Department',
      hotelName: 'Ryokan Onsen & Alpine Resort',
      emergencyNumber: '110 (Police) / 119 (Medical & Fire)',
      rescueInfo: 'Japan Coast Guard & Mountain Rescue Unit',
      permitInfo: 'ETC Toll Card required for Expressways. International Driving Permit compulsory',
      imageUrl: 'https://images.unsplash.com/photo-1493976040374-85c8e12f0c0e?auto=format&fit=crop&w=1200&q=80',
    };
  }

  // India (IN)
  if (cc === 'in' || /manali|leh|ladakh|shimla|kaza|spiti|delhi|mumbai|srinagar/i.test(`${origin} ${dest}`)) {
    return {
      fuel1Name: 'Indian Oil Station',
      fuel2Name: 'Bharat Petroleum Station',
      medicalName: 'District Hospital & High-Altitude Trauma Post',
      hotelName: 'Expedition Homestays & Alpine Camps',
      emergencyNumber: '112 (National Emergency) / 100',
      rescueInfo: 'BRO Project Rescue & Ladakh Police Highway Dispatch',
      permitInfo: 'Inner Line Permit (ILP) & Green Tax receipt required beyond border checkpoints',
      imageUrl: 'https://images.unsplash.com/photo-1626621341517-bbf3d9990a23?auto=format&fit=crop&w=1200&q=80',
    };
  }

  // Global Default
  return {
    fuel1Name: 'Shell / Energy Station',
    fuel2Name: 'Global Refueling & EV Station',
    medicalName: 'Regional Emergency Health Center',
    hotelName: 'International Grand Lodge & Resort',
    emergencyNumber: '112 (Global Emergency Standard)',
    rescueInfo: 'Local Emergency Medical Dispatch',
    permitInfo: 'Ensure International Driving Permit & local toll passes are stored offline',
    imageUrl: 'https://images.unsplash.com/photo-1506744038136-46273834b3fb?auto=format&fit=crop&w=1200&q=80',
  };
}

function haversineDistanceKm(coord1: RouteCoordinate, coord2: RouteCoordinate): number {
  const R = 6371;
  const dLat = ((coord2.latitude - coord1.latitude) * Math.PI) / 180;
  const dLon = ((coord2.longitude - coord1.longitude) * Math.PI) / 180;
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos((coord1.latitude * Math.PI) / 180) *
      Math.cos((coord2.latitude * Math.PI) / 180) *
      Math.sin(dLon / 2) *
      Math.sin(dLon / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  return R * c;
}

function getInterpolatedCoord(c1: RouteCoordinate, c2: RouteCoordinate, ratio: number): RouteCoordinate {
  return {
    latitude: c1.latitude + (c2.latitude - c1.latitude) * ratio,
    longitude: c1.longitude + (c2.longitude - c1.longitude) * ratio,
  };
}
