import { useCallback, useEffect, useState } from "react";
import { Activity, Database, HardDrive, MemoryStick, RefreshCw, Server, Timer } from "lucide-react";
import { request } from "@/lib/api";
import { Panel } from "@/components/shared/ManagementUI";
import Badge from "@/components/ui/Badge";

const REFRESH_MS = 30000;
const UMBRAL_MEMORIA = 85; // % (coincide con la matriz de monitoreo del informe)
const UMBRAL_ERRORES = 1;  // % de respuestas 5xx

// Lee un valor de la respuesta de /actuator/metrics/{nombre}
const valor = (metric, statistic = "VALUE") =>
    metric?.measurements?.find(m => m.statistic === statistic)?.value ?? null;

const mb = bytes => (bytes == null ? "—" : `${(bytes / 1024 / 1024).toFixed(0)} MB`);
const gb = bytes => (bytes == null ? "—" : `${(bytes / 1024 / 1024 / 1024).toFixed(1)} GB`);

function formatUptime(seconds) {
    if (seconds == null) return "—";
    const d = Math.floor(seconds / 86400);
    const h = Math.floor((seconds % 86400) / 3600);
    const m = Math.floor((seconds % 3600) / 60);
    return [d && `${d} d`, (d || h) && `${h} h`, `${m} min`].filter(Boolean).join(" ");
}

// Una métrica que no existe responde 404 (p. ej. aún no hubo errores 5xx): se toma como "sin datos"
async function metric(path) {
    try { return await request(`/actuator/metrics/${path}`); }
    catch (e) { if (e.status === 404) return null; throw e; }
}

function Kpi({ icon: Icon, title, value, detail, badge }) {
    return (
        <Panel>
            <div className="flex items-start justify-between gap-3">
                <span className="rounded-lg bg-blue-50 p-3 text-blue-600"><Icon size={22} aria-hidden="true" /></span>
                {badge}
            </div>
            <p className="mt-4 text-sm text-gray-500">{title}</p>
            <p className="mt-1 text-2xl font-bold text-gray-900">{value}</p>
            {detail && <p className="mt-1 text-xs text-gray-500">{detail}</p>}
        </Panel>
    );
}

export default function MonitoreoPage() {
    const [state, setState] = useState({ loading: true });
    const [updatedAt, setUpdatedAt] = useState(null);

    const load = useCallback(async () => {
        // 1) Salud: un 503 trae el estado DOWN en el cuerpo; cualquier otro fallo = sin respuesta
        let health = null, healthError = null;
        try { health = await request("/actuator/health"); }
        catch (e) { healthError = e.status === 503 ? "DOWN" : e.message; }

        // 2) Métricas (solo ADMINISTRADOR)
        try {
            const [used, max, uptime, http, http5xx, threads] = await Promise.all([
                metric("jvm.memory.used?tag=area:heap"),
                metric("jvm.memory.max?tag=area:heap"),
                metric("process.uptime"),
                metric("http.server.requests"),
                metric("http.server.requests?tag=outcome:SERVER_ERROR"),
                metric("jvm.threads.live"),
            ]);
            setState({
                loading: false, health, healthError,
                heapUsed: valor(used), heapMax: valor(max),
                uptime: valor(uptime),
                requests: valor(http, "COUNT") ?? 0,
                maxTime: valor(http, "MAX"),
                errors5xx: valor(http5xx, "COUNT") ?? 0,
                threads: valor(threads),
            });
        } catch (e) {
            setState({ loading: false, health, healthError, metricsError: e.message });
        }
        setUpdatedAt(new Date());
    }, []);

    useEffect(() => {
        load();
        const id = setInterval(load, REFRESH_MS);
        return () => clearInterval(id);
    }, [load]);

    if (state.loading) return <p className="p-8 text-gray-500">Consultando el estado del sistema...</p>;

    const status = state.health?.status ?? "DOWN";
    const up = status === "UP";
    const db = state.health?.components?.db;
    const disk = state.health?.components?.diskSpace?.details;
    const memPct = state.heapMax > 0 ? (state.heapUsed / state.heapMax) * 100 : null;
    const errPct = state.requests > 0 ? (state.errors5xx / state.requests) * 100 : 0;
    const diskPct = disk?.total ? ((disk.total - disk.free) / disk.total) * 100 : null;

    return (
        <div className="space-y-6">
            <div className="flex flex-wrap items-start justify-between gap-4">
                <div>
                    <h1 className="flex items-center gap-3 text-2xl font-bold text-gray-900">
                        <Activity className="text-blue-600" size={30} aria-hidden="true" /> Monitoreo del sistema
                    </h1>
                    <p className="mt-1 text-sm text-gray-500">
                        Salud y rendimiento del servidor. Se actualiza cada {REFRESH_MS / 1000} s
                        {updatedAt && <> · última consulta {updatedAt.toLocaleTimeString("es-PE")}</>}.
                    </p>
                </div>
                <button type="button" onClick={load}
                    className="inline-flex items-center gap-2 rounded-xl border-2 border-brand px-4 py-2 text-sm font-semibold text-brand transition hover:bg-brand hover:text-white">
                    <RefreshCw size={16} aria-hidden="true" /> Actualizar
                </button>
            </div>

            {state.healthError && state.healthError !== "DOWN" && (
                <p role="alert" className="rounded-lg bg-red-50 p-4 text-sm text-red-700">{state.healthError}</p>
            )}
            {state.metricsError && (
                <p role="alert" className="rounded-lg bg-amber-50 p-4 text-sm text-amber-800">
                    No se pudieron leer las métricas: {state.metricsError}
                </p>
            )}

            <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 xl:grid-cols-4">
                <Kpi icon={Server} title="Estado general" value={up ? "Operativo" : "Con fallas"}
                    badge={<Badge variant={up ? "success" : "danger"}>{status}</Badge>}
                    detail="Respuesta de /actuator/health" />
                <Kpi icon={Database} title="Base de datos (PostgreSQL)" value={db ? db.status : "—"}
                    badge={db && <Badge variant={db.status === "UP" ? "success" : "danger"}>{db.status}</Badge>}
                    detail={db?.details?.database ? `Motor: ${db.details.database}` : "Detalle visible solo con rol autorizado"} />
                <Kpi icon={MemoryStick} title="Memoria de la JVM (heap)"
                    value={memPct == null ? "—" : `${memPct.toFixed(0)} %`}
                    badge={memPct != null && <Badge variant={memPct > UMBRAL_MEMORIA ? "danger" : "success"}>
                        {memPct > UMBRAL_MEMORIA ? "Alta" : "Normal"}</Badge>}
                    detail={`${mb(state.heapUsed)} de ${mb(state.heapMax)} · umbral ${UMBRAL_MEMORIA} %`} />
                <Kpi icon={HardDrive} title="Espacio en disco"
                    value={diskPct == null ? "—" : `${diskPct.toFixed(0)} % usado`}
                    badge={diskPct != null && <Badge variant={diskPct > 80 ? "danger" : "success"}>
                        {diskPct > 80 ? "Alto" : "Normal"}</Badge>}
                    detail={disk ? `${gb(disk.free)} libres de ${gb(disk.total)}` : undefined} />
            </div>

            <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 xl:grid-cols-4">
                <Kpi icon={Timer} title="Tiempo en línea" value={formatUptime(state.uptime)}
                    detail="Desde el último arranque de la aplicación" />
                <Kpi icon={Activity} title="Peticiones HTTP atendidas" value={state.requests ?? "—"}
                    detail={state.maxTime != null ? `Tiempo máximo de respuesta: ${(state.maxTime * 1000).toFixed(0)} ms` : undefined} />
                <Kpi icon={Server} title="Errores 5xx" value={state.errors5xx ?? "—"}
                    badge={<Badge variant={errPct > UMBRAL_ERRORES ? "danger" : "success"}>{errPct.toFixed(2)} %</Badge>}
                    detail={`Umbral de atención: ${UMBRAL_ERRORES} % de las peticiones`} />
                <Kpi icon={Activity} title="Hilos activos de la JVM" value={state.threads ?? "—"} />
            </div>

            <Panel>
                <h2 className="text-lg font-semibold text-gray-900">Otras fuentes de registro</h2>
                <p className="mt-2 text-sm text-gray-600">
                    Los eventos de trazabilidad (sesiones, pedidos, comprobantes y accesos rechazados) se consultan en
                    <code className="mx-1 rounded bg-gray-100 px-1.5 py-0.5 text-xs">auditoria.log</code>
                    y los errores técnicos en
                    <code className="mx-1 rounded bg-gray-100 px-1.5 py-0.5 text-xs">roker-peru.log</code>,
                    dentro de la carpeta <code className="rounded bg-gray-100 px-1.5 py-0.5 text-xs">logs</code> de Tomcat.
                </p>
            </Panel>
        </div>
    );
}