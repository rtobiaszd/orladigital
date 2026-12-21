"use client";

import React, { useEffect, useRef, useState } from "react";
import L from "leaflet";
import "leaflet/dist/leaflet.css";
import { LocateFixed } from "lucide-react";
import { type LogFiscalizacao } from "@/lib/types";

interface OrlaLeafletMapProps {
  logs: LogFiscalizacao[];
}

export function OrlaLeafletMap({ logs }: OrlaLeafletMapProps) {
  const containerRef = useRef<HTMLDivElement>(null);
  const mapRef = useRef<L.Map | null>(null);
  const layerRef = useRef<L.LayerGroup | null>(null);
  const gpsRef = useRef<L.CircleMarker | null>(null);
  const [gpsStatus, setGpsStatus] = useState("Matinhos/PR (padrão)");

  useEffect(() => {
    if (!containerRef.current || mapRef.current) return;

    const map = L.map(containerRef.current).setView([-25.8185, -48.5322], 15);
    L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
      maxZoom: 19,
      attribution: "&copy; OpenStreetMap contributors",
    }).addTo(map);

    layerRef.current = L.layerGroup().addTo(map);
    mapRef.current = map;

    return () => {
      map.remove();
      mapRef.current = null;
      layerRef.current = null;
    };
  }, []);

  useEffect(() => {
    const map = mapRef.current;
    const layer = layerRef.current;
    if (!map || !layer) return;

    layer.clearLayers();
    logs.forEach((log) => {
      const color =
        log.status === "REGULAR"
          ? "#087F3D"
          : log.status === "ADVERTENCIA"
            ? "#D85600"
            : "#C41E22";

      L.circleMarker([log.lat, log.lng], {
        radius: 10,
        fillColor: color,
        color: "#ffffff",
        weight: 2.5,
        fillOpacity: 0.9,
      })
        .bindPopup(
          `<div style="font-family:sans-serif;min-width:180px">
            <strong style="color:${color}">${log.status}</strong> — <code>${log.token_qr}</code><br/>
            <span style="font-size:12px">${log.observacao || "Sem observação"}</span><br/>
            <span style="font-size:11px;color:#64748b">${new Date(log.criado_em).toLocaleString("pt-BR")}</span>
          </div>`
        )
        .addTo(layer);
    });
  }, [logs]);

  function handleLocateUser() {
    if (!navigator.geolocation || !mapRef.current) {
      setGpsStatus("Geolocalização indisponível no navegador");
      return;
    }
    setGpsStatus("Obtendo GPS real...");
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        const { latitude, longitude } = pos.coords;
        const map = mapRef.current;
        if (!map) return;
        if (gpsRef.current) map.removeLayer(gpsRef.current);
        gpsRef.current = L.circleMarker([latitude, longitude], {
          radius: 9,
          fillColor: "#0E7490",
          color: "#ffffff",
          weight: 3,
          fillOpacity: 1,
        })
          .bindPopup("Sua posição GPS real")
          .addTo(map);
        map.setView([latitude, longitude], 16, { animate: true });
        setGpsStatus(`GPS real: ${latitude.toFixed(5)}, ${longitude.toFixed(5)}`);
      },
      () => {
        setGpsStatus("Permissão de GPS negada (usando Matinhos/PR)");
      },
      { enableHighAccuracy: true, timeout: 10000 }
    );
  }

  return (
    <div className="relative rounded-xl overflow-hidden border border-slate-200">
      <div ref={containerRef} className="w-full h-[320px] z-0" />
      <div className="absolute top-3 right-3 z-[400] flex items-center gap-2">
        <span className="hidden sm:inline-block text-[11px] font-mono font-bold bg-white/95 border border-slate-300 px-2.5 py-1.5 rounded-lg shadow-sm text-slate-800">
          {gpsStatus}
        </span>
        <button
          onClick={handleLocateUser}
          className="px-3 py-1.5 rounded-lg bg-orla-navy text-white text-xs font-bold shadow-md hover:bg-orla-teal flex items-center gap-1.5 transition"
        >
          <LocateFixed className="w-3.5 h-3.5" />
          Meu GPS
        </button>
      </div>
    </div>
  );
}
