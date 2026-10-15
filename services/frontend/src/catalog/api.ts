export async function request<T>(
  path: string,
  init: RequestInit = {},
): Promise<T> {
  const response = await fetch(`/api${path}`, {
    ...init,
    credentials: "same-origin",
    headers: { ...init.headers, "Content-Type": "application/json" },
  });
  if (!response.ok) {
    let message = "Não foi possível contactar o serviço. Tenta novamente.";
    try {
      const body: unknown = await response.json();
      if (
        typeof body === "object" &&
        body &&
        "error" in body &&
        typeof body.error === "string"
      )
        message = body.error;
    } catch {
      /* use the actionable default */
    }
    throw new Error(message);
  }
  return response.json() as Promise<T>;
}
export function message(error: unknown): string {
  return error instanceof Error ? error.message : "Ocorreu um erro inesperado.";
}
