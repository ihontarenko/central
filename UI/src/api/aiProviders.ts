import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query"
import { httpClient } from "@/api/httpClient"
import type { AiProviderConfigurationResponse, UpsertAiProviderConfigurationRequest } from "@/api/types"

// Scoped per application (mirrors translations.ts's own per-application query key) — Moneta,
// Innoventa, and Central each run their own provider/model/key, so the list query key includes
// application while mutations invalidate the bare ["ai-providers"] prefix, which TanStack Query
// matches against every application's cached list regardless of which one changed.
const QUERY_KEY = ["ai-providers"]

export function useAiProviderConfigurations(application: string) {
  return useQuery({
    queryKey: [...QUERY_KEY, application],
    queryFn: () =>
      httpClient
        .get<AiProviderConfigurationResponse[]>("/admin/ai/providers", { params: { application } })
        .then((response) => response.data),
  })
}

export function useCreateAiProviderConfiguration() {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (request: UpsertAiProviderConfigurationRequest) =>
      httpClient
        .post<AiProviderConfigurationResponse>("/admin/ai/providers", request)
        .then((response) => response.data),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: QUERY_KEY })
    },
  })
}

export function useUpdateAiProviderConfiguration(id: string) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (request: UpsertAiProviderConfigurationRequest) =>
      httpClient
        .put<AiProviderConfigurationResponse>(`/admin/ai/providers/${encodeURIComponent(id)}`, request)
        .then((response) => response.data),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: QUERY_KEY })
    },
  })
}

export function useActivateAiProviderConfiguration() {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (id: string) =>
      httpClient
        .post<AiProviderConfigurationResponse>(`/admin/ai/providers/${encodeURIComponent(id)}/activate`)
        .then((response) => response.data),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: QUERY_KEY })
    },
  })
}

export function useDeleteAiProviderConfiguration() {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: (id: string) => httpClient.delete(`/admin/ai/providers/${encodeURIComponent(id)}`),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: QUERY_KEY })
    },
  })
}
