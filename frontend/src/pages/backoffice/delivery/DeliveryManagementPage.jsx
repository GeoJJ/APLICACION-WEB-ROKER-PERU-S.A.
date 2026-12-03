import { useState } from "react";
import { Truck, FileText, MapPin, Phone, User, ShieldCheck } from "lucide-react";
import { useBackOffice } from "@/components/layout/backoffice/BackOfficeProvider";
import { LABEL_EN_RUTA, LABEL_ENTREGADO } from "@/lib/deliveryApi";

import {
  SectionHeader,
  Panel,
  SearchBox,
  Modal,
  Field,
} from "@/components/shared/ManagementUI";
import DataTable from "@/components/shared/DataTable";
import Button from "@/components/ui/Button";
import Badge from "@/components/ui/Badge";

export default function DeliveryManagementPage({ history = false }) {
  const { data, saveDelivery, readOnly } = useBackOffice();
  const [tab, setTab] = useState("enruta");
  const [search, setSearch] = useState("");
  const [date, setDate] = useState("");
  const [draft, setDraft] = useState(null);
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);

  const groups = {
    enruta: data.deliveries.filter((d) => d.estado === LABEL_EN_RUTA),
    entregados: data.deliveries.filter((d) => d.estado === LABEL_ENTREGADO),
  };

  const rows = (history ? groups.entregados : groups[tab]).filter(
    (d) =>
      `${d.id} ${d.cliente}`.toLowerCase().includes(search.toLowerCase()) &&
      (!date || d.fecha === date),
  );

  // Si el pedido ya estaba entregado al abrirlo, solo se consulta
  const original = draft && data.deliveries.find((d) => d.id === draft.id);
  const finished = history || original?.estado === LABEL_ENTREGADO;

  function open(d) {
    setError("");
    setDraft({ ...d, codigoEntrega: "" });
  }

  async function save() {
    console.log("ESTADO:", draft.estado);
    console.log("CÓDIGO:", draft.codigoEntrega);
    console.log("LONGITUD:", draft.codigoEntrega?.length);
    console.log("VALIDACIÓN:", /^\d{6}$/.test(draft.codigoEntrega || ""));
    if (
      draft.estado === LABEL_ENTREGADO &&
      ! /^\d{6}$/.test(draft.codigoEntrega || "")) {
      setError("Codigo incorrecto.");
      return;
    }
    if (draft.estado === LABEL_EN_RUTA && !draft.observaciones?.trim()) {
      setError("Si no se pudo entregar, escribe una observación con el motivo.");
      return;
    }
    setError("");
    setSaving(true);
    console.log("ESTADO:", draft.estado);
    console.log("CÓDIGO:", draft.codigoEntrega);
    console.log("ID PEDIDO:", draft.idPedido);
    const ok = await saveDelivery(draft);
    console.log("RESPUESTA SAVE DELIVERY:", ok);
    console.log("RESULTADO:", ok);
    setSaving(false);
    if (ok) {
      setDraft(null);
    }
  }

  return (
    <>
      <SectionHeader
        icon={history ? FileText : Truck}
        title={history ? "Historial de Entregas" : "Mis Entregas Asignadas"}
        description={
          history
            ? "Consulta las entregas realizadas."
            : "Revisa tus pedidos en ruta y registra cuando los entregues."
        }
      />

      <Panel>
        {!history && (
          <div className="mb-6 flex flex-wrap gap-2">
            {[
              ["enruta", "En ruta"],
              ["entregados", "Entregadas"],
            ].map(([id, label]) => (
              <Button
                key={id}
                size="sm"
                variant={tab === id ? "primary" : "outline"}
                onClick={() => setTab(id)}
              >
                {label} ({groups[id].length})
              </Button>
            ))}
          </div>
        )}

        <div className="mb-6 flex flex-wrap items-end gap-3">
          <SearchBox
            value={search}
            onChange={setSearch}
            placeholder="Buscar pedido o cliente..."
          />
          {/* Solo las entregadas tienen fecha de entrega */}
          {(history || tab === "entregados") && (
            <Field label="Fecha de entrega">
              <input
                className="bo-input"
                type="date"
                value={date}
                onChange={(e) => setDate(e.target.value)}
              />
            </Field>
          )}
        </div>

        <DataTable
          rows={rows}
          columns={[
            { key: "id", label: "Pedido" },
            { key: "cliente", label: "Cliente" },
            { key: "direccion", label: "Dirección" },
            {
              key: "estado",
              label: "Estado",
              render: (d) => (
                <Badge variant={d.estado === LABEL_ENTREGADO ? "success" : "info"}>
                  {d.estado}
                </Badge>
              ),
            },
            {
              key: "accion",
              label: "",
              render: (d) => (
                <Button size="sm" variant="outline" onClick={() => open(d)}>
                  {d.estado === LABEL_ENTREGADO ? "Ver detalle" : "Gestionar"}
                </Button>
              ),
            },
          ]}
        />
      </Panel>

      {draft && (
        <Modal title={`Entrega ${draft.id}`} onClose={() => setDraft(null)}>
          <form onSubmit={(e) => { e.preventDefault(); save(); }} className="grid gap-6">
            {/* Resumen del pedido */}
            <section className="rounded-xl border border-gray-200 p-4">
              <div className="mb-3 flex items-center justify-between gap-3">
                <p className="flex items-center gap-2 font-semibold">
                  <User size={16} className="text-gray-400" aria-hidden="true" />
                  {draft.cliente}
                </p>
                <Badge variant={finished ? "success" : "info"}>
                  {original?.estado || draft.estado}
                </Badge>
              </div>
              <p className="flex items-start gap-2 text-sm text-gray-600">
                <MapPin size={16} className="mt-0.5 shrink-0 text-gray-400" aria-hidden="true" />
                {draft.direccion}
              </p>
              {draft.telefono && (
                <a
                  className="mt-3 inline-flex items-center gap-2 rounded-lg bg-gray-50 px-3 py-2 text-sm font-medium text-brand hover:bg-gray-100"
                  href={`tel:${draft.telefono.replaceAll(" ", "")}`}
                >
                  <Phone size={16} aria-hidden="true" />
                  Llamar al {draft.telefono}
                </a>
              )}
              {draft.fechaEntrega && (
                <p className="mt-3 text-sm text-gray-500">
                  Entregado el {draft.fechaEntrega}
                </p>
              )}
            </section>

            {!finished && (
              <Field label="Resultado de la entrega">
                <div className="grid grid-cols-2 gap-2" role="group" aria-label="Estado">
                  {[LABEL_EN_RUTA, LABEL_ENTREGADO].map((s) => (
                    <button
                      key={s}
                      type="button"
                      aria-pressed={draft.estado === s}
                      onClick={() => {
                        setError("");
                        setDraft({ ...draft, estado: s });
                      }}
                      className={`rounded-lg border px-4 py-3 text-sm font-medium transition-colors focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 ${draft.estado === s
                        ? "border-brand bg-brand text-white"
                        : "border-gray-300 bg-white text-gray-700 hover:bg-gray-50"
                        }`}
                    >
                      {s === LABEL_EN_RUTA ? "En ruta" : "Entregado"}
                    </button>
                  ))}
                </div>
              </Field>
            )}

            <Field label="Observaciones">
              <textarea
                readOnly={finished}
                className="bo-input"
                rows={3}
                placeholder={
                  finished
                    ? "Sin observaciones."
                    : draft.estado === LABEL_EN_RUTA
                      ? "Ej. Cliente ausente, se reintenta más tarde."
                      : "Ej. Entregado en recepción."
                }
                value={draft.observaciones || ""}
                onChange={(e) => setDraft({ ...draft, observaciones: e.target.value })}
              />
            </Field>

            <Field label="Código de verificación del cliente">
              {finished ? (
                <p className="flex items-center gap-2 rounded-xl border border-gray-200 p-4 text-sm text-gray-600">
                  <ShieldCheck size={16} aria-hidden="true" />
                  Entrega completada.
                </p>
              ) : draft.estado !== LABEL_ENTREGADO ? (
                <p className="rounded-xl border border-dashed border-gray-300 p-4 text-sm text-gray-500">
                  El código se solicita únicamente cuando marcas la entrega como entregada.
                </p>
              ) : (
                <div>
                  <input
                    className="bo-input text-center text-2xl tracking-[0.5em]"
                    inputMode="numeric"
                    autoComplete="one-time-code"
                    maxLength={6}
                    placeholder="000000"
                    value={draft.codigoEntrega || ""}
                    onChange={(e) =>
                      setDraft({
                        ...draft,
                        codigoEntrega: e.target.value.replace(/\D/g, "").slice(0, 6),
                      })
                    }
                  />
                  <p className="mt-2 text-xs text-gray-500">
                    Pide al cliente el código de 6 dígitos que recibió por correo.
                  </p>
                </div>
              )}
            </Field>

            {error && (
              <p role="alert" className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
                {error}
              </p>
            )}

            {!finished && (
              <div className="flex justify-end gap-2">
                <Button type="button" variant="outline" onClick={() => setDraft(null)}>
                  Cancelar
                </Button>
                <Button type="submit" disabled={readOnly || saving}>
                  Guardar entrega
                </Button>
              </div>
            )}
          </form>
        </Modal>
      )}
    </>
  );
}