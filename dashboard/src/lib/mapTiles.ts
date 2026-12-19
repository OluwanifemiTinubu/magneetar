/**
 * Basemap tiles — one resolver for every map in the app.
 *
 * The dashboard is dark-first, so the basemap has to be dark too. Resolution
 * order:
 *
 *   1. NEXT_PUBLIC_MAP_TILE_URL  — explicit override, used verbatim
 *   2. MapTiler dark-matter      — when NEXT_PUBLIC_MAPTILER_KEY is set at build time
 *   3. Esri World Dark Gray      — no key required, designed for dark UIs
 *
 * Esri's dark style gives real dark road colours and a separate transparent
 * label layer, so the map sits inside the dark shell instead of fighting it.
 * Both map components import from here so they cannot drift apart again.
 */

const MAPTILER_KEY = process.env.NEXT_PUBLIC_MAPTILER_KEY || '';
const EXPLICIT_URL = process.env.NEXT_PUBLIC_MAP_TILE_URL || '';

const ESRI_DARK_URL =
  'https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/{z}/{y}/{x}';
const ESRI_LABELS_URL =
  'https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Reference/MapServer/tile/{z}/{y}/{x}';
const ESRI_DARK_ATTRIBUTION =
  '&copy; <a href="https://www.esri.com/">Esri</a> &mdash; Esri, HERE, Garmin, &copy; OpenStreetMap contributors';

const MAPTILER_DARK_URL = `https://api.maptiler.com/maps/dark-matter/{z}/{x}/{y}.png?key=${MAPTILER_KEY}`;
const MAPTILER_ATTRIBUTION = `&copy; <a href="https://www.maptiler.com/copyright/">MapTiler</a> &copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors`;

export interface Basemap {
  url: string;
  attribution: string;
  /** Highest zoom the provider serves natively; Leaflet upsamples beyond it. */
  maxNativeZoom: number;
  /**
   * Optional transparent labels overlay (street + place names) drawn on top of
   * the base tiles. Esri's dark base has no labels of its own.
   */
  labelsUrl?: string;
}

export const BASEMAP: Basemap = (() => {
  if (EXPLICIT_URL) {
    return { url: EXPLICIT_URL, attribution: '', maxNativeZoom: 19 };
  }
  if (MAPTILER_KEY) {
    return {
      url: MAPTILER_DARK_URL,
      attribution: MAPTILER_ATTRIBUTION,
      maxNativeZoom: 20,
    };
  }
  return {
    url: ESRI_DARK_URL,
    attribution: ESRI_DARK_ATTRIBUTION,
    maxNativeZoom: 16,
    labelsUrl: ESRI_LABELS_URL,
  };
})();
