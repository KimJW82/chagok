import { useEffect, useRef } from "react";
import L from "leaflet";
import { decodePolyline } from "@/lib/polyline";

export function RouteMap({ polyline, label }: { polyline: string; label: string }) {
  const el = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (!el.current) return;
    const pts = decodePolyline(polyline);
    const map = L.map(el.current, { zoomControl: true, attributionControl: true, scrollWheelZoom: false });
    L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
      maxZoom: 19,
      attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> 기여자',
    }).addTo(map);
    if (pts.length) {
      const line = L.polyline(pts, { color: "#0B6B4F", weight: 5, opacity: 0.9 }).addTo(map);
      L.circleMarker(pts[0], { radius: 7, color: "#fff", weight: 2, fillColor: "#0B6B4F", fillOpacity: 1 })
        .bindTooltip("출발")
        .addTo(map);
      L.circleMarker(pts[pts.length - 1], { radius: 7, color: "#1E2328", weight: 2, fillColor: "#F5B700", fillOpacity: 1 })
        .bindTooltip("도착")
        .addTo(map);
      map.fitBounds(line.getBounds(), { padding: [24, 24] });
    }
    return () => {
      map.remove();
    };
  }, [polyline]);
  return <div ref={el} className="h-72 w-full overflow-hidden rounded-lg border border-line" role="img" aria-label={label} />;
}
