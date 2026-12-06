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
import { formatMessage, messages } from "../shared/messages";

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
  label = messages.common.viewAll,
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
      <Info size={18} aria-hidden="true" />
      <div className="notice-body">{children}</div>
    </div>
  );
}
export function Empty({
  title = messages.common.noResultsTitle,
  description = messages.common.noResultsDescription,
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
          ? messages.score.high
          : value >= 50
            ? messages.score.moderate
            : messages.score.low}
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
  confirm = messages.common.confirmChange,
  confirmVariant = "danger",
}: {
  title: string;
  children: ReactNode;
  onClose: () => void;
  onConfirm: () => void | boolean | Promise<void | boolean>;
  confirm?: string;
  confirmVariant?: "primary" | "danger";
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
        <Button
          variant="ghost"
          onClick={onClose}
          aria-label={messages.common.closeDialog}
        >
          <X size={20} />
        </Button>
      </div>
      <div>{children}</div>
      <div className="actions">
        <Button variant="secondary" onClick={onClose}>
          {messages.common.cancel}
        </Button>
        <Button
          variant={confirmVariant}
          onClick={() => {
            if (onConfirm() !== false) onClose();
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
  readOnly?: boolean;
};
export function EditorForm({
  fields,
  submit = messages.common.saveChanges,
  onSave,
  cancelTo,
  footer,
  validate,
  submissionError,
  fieldErrors,
  submitting = false,
}: {
  fields: Field[];
  submit?: string;
  onSave: (values: Record<string, string>) => void | Promise<void>;
  cancelTo: string;
  footer?: ReactNode;
  validate?: (values: Record<string, string>, ctx: z.RefinementCtx) => void;
  submissionError?: string;
  fieldErrors?: Record<string, string>;
  submitting?: boolean;
}) {
  const schema = z
    .object(
      Object.fromEntries(
        fields.map((f) => {
          let rule = z.string();
          if (f.required)
            rule = rule.min(
              1,
              formatMessage(messages.validation.required, { label: f.label }),
            );
          if (f.type === "email")
            rule = rule.email(messages.validation.email);
          if (f.type === "password")
            rule = rule.min(8, messages.validation.minPassword);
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
          message: messages.validation.passwordMatch,
        });
    });
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
    setError,
  } = useForm<Record<string, string>>({
    resolver: zodResolver(schema),
    defaultValues: Object.fromEntries(
      fields.map((f) => [f.name, f.value ?? ""]),
    ),
  });
  useEffect(() => {
    Object.entries(fieldErrors ?? {}).forEach(([field, message]) => {
      setError(field, { type: "server", message });
    });
  }, [fieldErrors, setError]);
  const id = useId();
  return (
    <form
      className="editor"
      onSubmit={handleSubmit(onSave)}
      aria-busy={isSubmitting}
      noValidate
    >
      <p className="caption">{messages.common.fieldsRequired}</p>
      {submissionError && <Notice danger>{submissionError}</Notice>}
      {Object.keys(errors).length > 0 && (
        <Notice danger>
          {messages.validation.correctFields}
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
                <option value="">{messages.common.selectOption}</option>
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
                readOnly={f.readOnly}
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
          {messages.common.cancel}
        </ActionLink>
        <Button type="submit" disabled={isSubmitting || submitting}>
          {submit}
          <ArrowRight size={16} />
        </Button>
      </div>
      {(isSubmitting || submitting) && (
        <p role="status">{messages.common.loading}</p>
      )}
    </form>
  );
}
export function SearchInput({
  value,
  onChange,
  placeholder = messages.common.search,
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
          ? formatMessage(messages.common.resultsRange, {
              first: (page - 1) * size + 1,
              last: Math.min(page * size, total),
              total,
            })
          : messages.common.resultsEmpty}
      </span>
      <div className="actions">
        <Button
          variant="secondary"
          disabled={page === 1}
          onClick={() => onChange(page - 1)}
        >
          {messages.common.previous}
        </Button>
        <span aria-live="polite">
          {formatMessage(messages.common.page, { page })}
        </span>
        <Button
          variant="secondary"
          disabled={page * size >= total}
          onClick={() => onChange(page + 1)}
        >
          {messages.common.next}
        </Button>
      </div>
    </div>
  );
}
