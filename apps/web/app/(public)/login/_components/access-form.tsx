"use client";

import { useRef, useState, type SubmitEvent } from "react";
import { useRouter } from "next/navigation";
import { Eye, EyeOff, KeyRound, LogIn, WifiOff } from "lucide-react";
import { toast } from "sonner";

import { Button } from "@/components/ui/button";
import {
  Field,
  FieldError,
  FieldGroup,
  FieldLabel,
} from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import {
  InputGroup,
  InputGroupAddon,
  InputGroupButton,
  InputGroupInput,
} from "@/components/ui/input-group";
import { Spinner } from "@/components/ui/spinner";
import { signIn } from "@/lib/access/sign-in";
import type { SignInResult } from "@/lib/access/session";
import { cn } from "@/lib/utils";
import { AccessToaster } from "./access-toaster";

type Status = "idle" | "pending" | Exclude<SignInResult["status"], "success">;
const signInErrorToastId = "sign-in-error";

const inputText =
  "text-[15px] font-medium placeholder:text-placeholder md:text-[15px]";
const labelStyle = "text-sm leading-4.5 font-semibold text-foreground";

export function AccessForm() {
  const router = useRouter();
  const email = useRef<HTMLInputElement>(null);
  const password = useRef<HTMLInputElement>(null);
  const submitting = useRef(false);

  const [status, setStatus] = useState<Status>("idle");
  const [visible, setVisible] = useState(false);
  const [errors, setErrors] = useState({ email: false, password: false });

  const pending = status === "pending";
  const unavailable = status === "unavailable";

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();

    if (submitting.current || !email.current || !password.current) {
      return;
    }

    toast.dismiss(signInErrorToastId);
    const invalid = {
      email: !email.current.validity.valid,
      password: !password.current.validity.valid,
    };
    setErrors(invalid);

    if (invalid.email || invalid.password) {
      (invalid.email ? email : password).current?.focus();
      return;
    }

    submitting.current = true;
    setStatus("pending");

    const result = await signIn({
      email: email.current.value,
      password: password.current.value,
    });
    if (result.status === "success") {
      router.replace("/balances");
      return;
    }

    submitting.current = false;
    setStatus(result.status);

    const serviceUnavailable = result.status === "unavailable";
    const ErrorIcon = serviceUnavailable ? WifiOff : KeyRound;
    toast.error(
      serviceUnavailable
        ? "Servicio no disponible"
        : "Credenciales incorrectas",
      {
        id: signInErrorToastId,
        icon: <ErrorIcon aria-hidden className="size-5" />,
        description: serviceUnavailable
          ? "Intentá de nuevo en unos minutos."
          : "Revisá el correo y la contraseña.",
      },
    );
  }

  function edit(field: keyof typeof errors, valid: boolean) {
    if (valid && errors[field]) {
      setErrors((previous) => ({ ...previous, [field]: false }));
    }

    if (!pending) {
      setStatus("idle");
    }
  }

  return (
    <div
      className={cn(
        "LoginLayout-form",
        (errors.email || errors.password) && "is-invalid",
      )}
    >
      <form
        method="post"
        noValidate
        onSubmit={submit}
        aria-labelledby="access-title"
      >
        <div className="flex flex-col gap-2">
          <h1
            id="access-title"
            className="text-[34px] leading-11 font-semibold tracking-[-1.6px] md:text-[40px] md:leading-13 lg:text-[44px] lg:leading-14.25"
          >
            Iniciá sesión
          </h1>
          <p className="text-[15px] leading-4.75 text-muted-foreground md:text-base md:leading-5.25">
            Ingresá con tu cuenta de prueba.
          </p>
        </div>
        <FieldGroup className="gap-4.5">
          <Field>
            <FieldLabel htmlFor="access-email" className={labelStyle}>
              Correo electrónico
            </FieldLabel>
            <Input
              ref={email}
              id="access-email"
              type="email"
              required
              autoComplete="username"
              autoCapitalize="none"
              spellCheck={false}
              readOnly={pending}
              placeholder="nombre@ejemplo.com"
              aria-invalid={errors.email}
              aria-describedby={errors.email ? "email-error" : undefined}
              onChange={(e) => edit("email", e.currentTarget.validity.valid)}
              className={cn(inputText, "h-12.5 rounded-lg bg-card px-3.25")}
            />
            {errors.email && (
              <FieldError
                id="email-error"
                className="text-[11px] leading-3.5 font-medium"
              >
                Ingresá un correo válido.
              </FieldError>
            )}
          </Field>
          <Field>
            <FieldLabel htmlFor="access-password" className={labelStyle}>
              Contraseña
            </FieldLabel>
            <InputGroup className="h-12.5 rounded-lg bg-card">
              <InputGroupInput
                ref={password}
                id="access-password"
                type={visible ? "text" : "password"}
                autoComplete="current-password"
                required
                readOnly={pending}
                placeholder="********"
                aria-invalid={errors.password}
                aria-describedby={
                  errors.password ? "password-error" : undefined
                }
                onChange={(e) =>
                  edit("password", e.currentTarget.validity.valid)
                }
                className={`h-full pl-2.75 ${inputText}`}
              />
              <InputGroupAddon
                align="inline-end"
                className="pr-2.75 has-[>button]:mr-0"
              >
                <InputGroupButton
                  onMouseDown={(event) => event.preventDefault()}
                  size="icon-sm"
                  className="size-10 text-muted-foreground"
                  aria-label={
                    visible ? "Ocultar contraseña" : "Mostrar contraseña"
                  }
                  onClick={() => setVisible((value) => !value)}
                >
                  {visible ? (
                    <EyeOff className="size-4.5" />
                  ) : (
                    <Eye className="size-4.5" />
                  )}
                </InputGroupButton>
              </InputGroupAddon>
            </InputGroup>
            {errors.password && (
              <FieldError
                id="password-error"
                className="text-[11px] leading-3.5 font-medium"
              >
                Ingresá tu contraseña.
              </FieldError>
            )}
          </Field>
        </FieldGroup>
        <Button
          type="submit"
          aria-disabled={pending}
          className="h-12.5 w-full gap-2.25 rounded-full border-0 text-[15px] font-semibold aria-disabled:cursor-wait"
        >
          {pending ? (
            <Spinner aria-hidden className="motion-reduce:animate-none" />
          ) : (
            <LogIn aria-hidden className="size-4" />
          )}
          {pending ? "Ingresando…" : unavailable ? "Reintentar" : "Ingresar"}
        </Button>
        <span className="sr-only" role="status">
          {pending ? "Ingresando…" : ""}
        </span>
      </form>
      <AccessToaster />
    </div>
  );
}
