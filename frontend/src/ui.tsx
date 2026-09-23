import {
  useEffect,
  useId,
  useRef,
  type ReactNode,
  type ButtonHTMLAttributes,
} from "react";
import { Link } from "react-router-dom";
import { ArrowRight, Check, Info, Search, X } from "lucide-react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";

export function Button({
  variant = "primary",
  children,
  ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: "primary" | "secondary" | "ghost" | "danger";
}) {
  return (
    <button className={`button ${variant}`} {...props}>
      {children}
    </button>
  );
}
export function ActionLink({
  to,
  children,
  secondary = false,
}: {
  to: string;
  children: ReactNode;
  secondary?: boolean;
}) {
  return (
    <Link className={`button ${secondary ? "secondary" : "primary"}`} to={to}>
      {children}
    </Link>
  );
}
export function Badge({
  children,
  tone,
}: {
  children: ReactNode;
  tone?: string;
}) {
  const label = String(children).toLowerCase();
  const color =
    tone ??
    (/completed|accepted|verified|published|active|high|primary/.test(label)
      ? "success"
      : /pending|review|moderate|processing/.test(label)
        ? "warning"
        : /failed|rejected|disabled|declined/.test(label)
          ? "danger"
          : /interview|shortlisted/.test(label)
            ? "brand"
            : "neutral");
  return <span className={`badge ${color}`}>{children}</span>;
}
export function Card({
  children,
  className = "",
}: {
  children: ReactNode;
  className?: string;
}) {
  return <section className={`card ${className}`}>{children}</section>;
}
export function PageHeader({
  title,
  subtitle,
  action,
}: {
  title: string;
  subtitle: string;
  action?: ReactNode;
}) {
  return (
    <div className="page-heading">
      <div>
        <h1 tabIndex={-1}>{title}</h1>
        <p>{subtitle}</p>
      </div>
      {action && <div className="actions">{action}</div>}
    </div>
  );
}
export function SectionHeading({
  title,
  to,
  label = "View all",
}: {
  title: string;
  to?: string;
  label?: string;
}) {
  return (
    <div className="section-heading">
      <h2>{title}</h2>
      {to && (
        <Link className="text-link" to={to}>
          {label}
          <ArrowRight size={16} />
        </Link>
      )}
    </div>
  );
}
export function Notice({
  children,
  danger = false,
}: {
  children: ReactNode;
  danger?: boolean;
}) {
  return (
    <div
      className={`notice ${danger ? "error" : ""}`}
      role={danger ? "alert" : "status"}
    >
      <Info size={18} />
      <div>{children}</div>
    </div>
  );
}
export function Empty({
  title = "No results found",
  description = "Try a different search or clear your filters.",
  action,
}: {
  title?: string;
  description?: string;
  action?: ReactNode;
}) {
  return (
    <div className="empty">
      <Search size={32} />
      <h3>{title}</h3>
      <p>{description}</p>
      {action}
    </div>
  );
}
export function Score({ value }: { value: number }) {
  return (
    <span
      className={`score ${value >= 80 ? "high" : value >= 50 ? "moderate" : "low"}`}
    >
      <span>{value}%</span>
      <small>
        {value >= 80
          ? "High match"
          : value >= 50
            ? "Moderate match"
            : "Low match"}
      </small>
    </span>
  );
}
export function Skills({
  items,
  missing = false,
}: {
  items: string[];
  missing?: boolean;
}) {
  return (
    <div className="chips">
      {items.map((item) => (
        <span className={`chip ${missing ? "missing" : ""}`} key={item}>
          {!missing && <Check size={12} />} {item}
        </span>
      ))}
    </div>
  );
}
export function Modal({
  title,
  children,
  onClose,
  onConfirm,
  confirm = "Confirm change",
}: {
  title: string;
  children: ReactNode;
  onClose: () => void;
  onConfirm: () => void;
  confirm?: string;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  const id = useId();
  useEffect(() => {
    const previous = document.activeElement as HTMLElement;
    const dialog = ref.current;
    dialog?.showModal();
    return () => {
      dialog?.close();
      previous?.focus();
    };
  }, []);
  return (
    <dialog
      ref={ref}
      aria-labelledby={id}
      onCancel={(e) => {
        e.preventDefault();
        onClose();
      }}
    >
      <div className="section-heading">
        <h2 id={id}>{title}</h2>
        <Button variant="ghost" onClick={onClose} aria-label="Close dialog">
          <X size={20} />
        </Button>
      </div>
      <p>{children}</p>
      <div className="actions">
        <Button variant="secondary" onClick={onClose}>
          Cancel
        </Button>
        <Button
          variant="danger"
          onClick={() => {
            onConfirm();
            onClose();
          }}
        >
          {confirm}
        </Button>
      </div>
    </dialog>
  );
}
export type Field = {
  name: string;
  label: string;
  type?: string;
  options?: string[];
  required?: boolean;
  value?: string;
  help?: string;
  rule?: z.ZodType<string>;
  autoComplete?: string;
};
export function EditorForm({
  fields,
  submit = "Save changes",
  onSave,
  cancelTo,
  footer,
  validate,
}: {
  fields: Field[];
  submit?: string;
  onSave: (values: Record<string, string>) => void | Promise<void>;
  cancelTo: string;
  footer?: ReactNode;
  validate?: (values: Record<string, string>, ctx: z.RefinementCtx) => void;
}) {
  const schema = z
    .object(
      Object.fromEntries(
        fields.map((f) => {
          let rule = z.string();
          if (f.required) rule = rule.min(1, `${f.label} is required.`);
          if (f.type === "email")
            rule = rule.email("Enter a valid email address.");
          if (f.type === "password")
            rule = rule.min(8, "Use at least 8 characters.");
          return [f.name, f.rule ?? rule];
        }),
      ),
    )
    .superRefine((values, ctx) => {
      validate?.(values, ctx);
      if (
        "confirmPassword" in values &&
        values.password !== values.confirmPassword
      )
        ctx.addIssue({
          code: "custom",
          path: ["confirmPassword"],
          message: "Passwords must match.",
        });
    });
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<Record<string, string>>({
    resolver: zodResolver(schema),
    defaultValues: Object.fromEntries(
      fields.map((f) => [f.name, f.value ?? ""]),
    ),
  });
  const id = useId();
  return (
    <form
      className="editor"
      onSubmit={handleSubmit(onSave)}
      aria-busy={isSubmitting}
      noValidate
    >
      <p className="caption">Fields marked * are required.</p>
      {Object.keys(errors).length > 0 && (
        <Notice danger>
          Please correct the highlighted fields. Your changes are still here.
        </Notice>
      )}
      <div className="form-grid">
        {fields.map((f) => (
          <div
            className={`field ${f.type === "textarea" ? "full" : ""}`}
            key={f.name}
          >
            <label htmlFor={`${id}-${f.name}`}>
              {f.label}
              {f.required ? " *" : ""}
            </label>
            {f.options ? (
              <select
                id={`${id}-${f.name}`}
                {...register(f.name)}
                aria-invalid={!!errors[f.name]}
                aria-describedby={`${id}-${f.name}-help`}
              >
                <option value="">Select an option</option>
                {f.options.map((o) => (
                  <option key={o}>{o}</option>
                ))}
              </select>
            ) : f.type === "textarea" ? (
              <textarea
                id={`${id}-${f.name}`}
                rows={4}
                {...register(f.name)}
                aria-invalid={!!errors[f.name]}
                aria-describedby={`${id}-${f.name}-help`}
              />
            ) : (
              <input
                id={`${id}-${f.name}`}
                type={f.type ?? "text"}
                {...register(f.name)}
                aria-invalid={!!errors[f.name]}
                aria-describedby={`${id}-${f.name}-help`}
                autoComplete={
                  f.autoComplete ??
                  (f.type === "password" ? "new-password" : undefined)
                }
              />
            )}
            <small
              id={`${id}-${f.name}-help`}
              className={errors[f.name] ? "field-error" : "muted"}
            >
              {String(errors[f.name]?.message ?? f.help ?? "")}
            </small>
          </div>
        ))}
      </div>
      {footer}
      <div className="form-actions">
        <ActionLink secondary to={cancelTo}>
          Cancel
        </ActionLink>
        <Button type="submit" disabled={isSubmitting}>
          {submit}
          <ArrowRight size={16} />
        </Button>
      </div>
      {isSubmitting && <p role="status">Please wait…</p>}
    </form>
  );
}
export function SearchInput({
  value,
  onChange,
  placeholder = "Search…",
}: {
  value: string;
  onChange: (value: string) => void;
  placeholder?: string;
}) {
  return (
    <label className="search-input">
      <Search size={18} />
      <span className="sr-only">{placeholder}</span>
      <input
        value={value}
        onChange={(e) => onChange(e.target.value)}
        placeholder={placeholder}
      />
    </label>
  );
}
export function Pagination({
  page,
  total,
  onChange,
  size = 3,
}: {
  page: number;
  total: number;
  onChange: (page: number) => void;
  size?: number;
}) {
  return (
    <div className="pagination">
      <span>
        {total
          ? `${(page - 1) * size + 1}–${Math.min(page * size, total)} of ${total}`
          : "0 results"}
      </span>
      <div className="actions">
        <Button
          variant="secondary"
          disabled={page === 1}
          onClick={() => onChange(page - 1)}
        >
          Previous
        </Button>
        <span aria-live="polite">Page {page}</span>
        <Button
          variant="secondary"
          disabled={page * size >= total}
          onClick={() => onChange(page + 1)}
        >
          Next
        </Button>
      </div>
    </div>
  );
}
