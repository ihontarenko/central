import { useState } from "react"
import { useForm, type UseFormReturn } from "react-hook-form"
import { zodResolver } from "@hookform/resolvers/zod"
import { z } from "zod"
import { Bot, Pencil, Plus, Trash2 } from "lucide-react"
import { toast } from "sonner"
import { Badge } from "@/components/ui/badge"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from "@/components/ui/dialog"
import { Form, FormControl, FormField, FormItem, FormLabel, FormMessage } from "@/components/ui/form"
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table"
import { PageHeader } from "@/components/PageHeader"
import { EmptyState } from "@/components/EmptyState"
import {
  useActivateAiProviderConfiguration,
  useAiProviderConfigurations,
  useCreateAiProviderConfiguration,
  useDeleteAiProviderConfiguration,
  useUpdateAiProviderConfiguration,
} from "@/api/aiProviders"
import type { AiProvider, AiProviderConfigurationResponse, UpsertAiProviderConfigurationRequest } from "@/api/types"

const PROVIDERS: AiProvider[] = ["ANTHROPIC", "OPENAI"]
const PROVIDER_LABELS: Record<AiProvider, string> = { ANTHROPIC: "Anthropic", OPENAI: "OpenAI" }

/** Grows as new products land here — same list TranslationsPage keeps for its own application picker. */
const KNOWN_APPLICATIONS = ["moneta", "innoventa", "central"]

/** RFC 7807 detail from the backend beats a generic toast, same convention as TranslationsPage. */
function errorDetail(error: unknown, fallback: string): string {
  if (typeof error === "object" && error !== null && "response" in error) {
    const response = (error as { response?: { data?: { detail?: string } } }).response
    if (response?.data?.detail) {
      return response.data.detail
    }
  }
  return fallback
}

const providerFormSchema = z.object({
  provider: z.enum(["ANTHROPIC", "OPENAI"]),
  model: z.string().min(1, "Model is required"),
  maxTokens: z.number().int().positive("Must be a positive number"),
  apiUrl: z.string().optional(),
  apiKey: z.string().optional(),
})

type ProviderFormValues = z.infer<typeof providerFormSchema>

function toRequest(values: ProviderFormValues, application: string): UpsertAiProviderConfigurationRequest {
  return {
    application,
    provider: values.provider,
    model: values.model,
    maxTokens: values.maxTokens,
    apiUrl: values.apiUrl?.trim() ? values.apiUrl.trim() : undefined,
    apiKey: values.apiKey?.trim() ? values.apiKey.trim() : undefined,
  }
}

export function AiProvidersPage() {
  const [application, setApplication] = useState(KNOWN_APPLICATIONS[0])
  const { data: configurations, isLoading } = useAiProviderConfigurations(application)

  return (
    <>
      <PageHeader
        title="AI Providers"
        description="Provider, model, and API key for the AI Assistant gateway (POST /api/ai/converse), scoped per application — edited here, takes effect on the very next request, no restart."
        actions={
          <div className="flex items-center gap-2">
            {/* Plain buttons, not a Select — same Radix-Popper-vs-zoom workaround TranslationsPage's
                app switcher already established. */}
            <div className="flex items-center rounded-md border p-0.5">
              {KNOWN_APPLICATIONS.map((option) => (
                <Button
                  key={option}
                  type="button"
                  size="sm"
                  variant={application === option ? "default" : "ghost"}
                  className="h-7 px-2.5 text-xs"
                  onClick={() => setApplication(option)}
                >
                  {option}
                </Button>
              ))}
            </div>
            <CreateProviderDialog application={application} />
          </div>
        }
      />

      <div className="space-y-4">
        {isLoading && <p className="text-sm text-muted-foreground">Loading…</p>}

        {!isLoading && (configurations ?? []).length === 0 && (
          <EmptyState
            icon={Bot}
            title="No AI provider configured"
            message={`No configuration yet for "${application}" — add one to power its AI Assistant gateway calls.`}
          />
        )}

        {!isLoading && (configurations ?? []).length > 0 && (
          // "Compact table style" — Ivan's name for this page's density; every other table in the
          // workspace now defaults to Innoventa's own table styling instead (see table.tsx).
          <Table variant="compact">
            <TableHeader>
              <TableRow>
                <TableHead>Provider</TableHead>
                <TableHead>Model</TableHead>
                <TableHead>Max tokens</TableHead>
                <TableHead>API URL</TableHead>
                <TableHead>API key</TableHead>
                <TableHead>Status</TableHead>
                <TableHead className="text-right">Actions</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {configurations?.map((configuration) => (
                <ProviderRow key={configuration.id} configuration={configuration} />
              ))}
            </TableBody>
          </Table>
        )}
      </div>
    </>
  )
}

function ProviderRow({ configuration }: { configuration: AiProviderConfigurationResponse }) {
  const activateConfiguration = useActivateAiProviderConfiguration()
  const deleteConfiguration = useDeleteAiProviderConfiguration()

  const handleActivate = () => {
    activateConfiguration.mutate(configuration.id, {
      onSuccess: () => toast.success(`${PROVIDER_LABELS[configuration.provider]} (${configuration.model}) is now active`),
      onError: (error) => toast.error(errorDetail(error, "Could not activate configuration")),
    })
  }

  const handleDelete = () => {
    if (!window.confirm(`Delete this ${PROVIDER_LABELS[configuration.provider]} configuration?`)) {
      return
    }
    deleteConfiguration.mutate(configuration.id, {
      onSuccess: () => toast.success("Configuration deleted"),
      onError: (error) => toast.error(errorDetail(error, "Could not delete — activate another configuration first")),
    })
  }

  return (
    <TableRow>
      <TableCell>
        <Badge variant="outline">{PROVIDER_LABELS[configuration.provider]}</Badge>
      </TableCell>
      <TableCell className="font-mono">{configuration.model}</TableCell>
      <TableCell className="text-muted-foreground">{configuration.maxTokens.toLocaleString()}</TableCell>
      <TableCell className="max-w-64 truncate text-muted-foreground" title={configuration.apiUrl ?? undefined}>
        {configuration.apiUrl ?? "Provider default"}
      </TableCell>
      <TableCell>
        <Badge variant={configuration.hasApiKey ? "secondary" : "destructive"}>
          {configuration.hasApiKey ? "Key set" : "No key"}
        </Badge>
      </TableCell>
      <TableCell>
        {configuration.active ? (
          <Badge>Active</Badge>
        ) : (
          <Button variant="outline" size="xs" onClick={handleActivate} disabled={activateConfiguration.isPending}>
            Activate
          </Button>
        )}
      </TableCell>
      <TableCell>
        <div className="flex items-center justify-end gap-1">
          <EditProviderDialog configuration={configuration} />
          <Button
            variant="ghost"
            size="icon-sm"
            onClick={handleDelete}
            disabled={configuration.active || deleteConfiguration.isPending}
            title={configuration.active ? "Activate another configuration first" : undefined}
          >
            <Trash2 />
          </Button>
        </div>
      </TableCell>
    </TableRow>
  )
}

function ProviderFormFields({
  form,
  isEditing,
  hasApiKey,
}: {
  form: UseFormReturn<ProviderFormValues>
  isEditing: boolean
  hasApiKey?: boolean
}) {
  return (
    <>
      <FormField
        control={form.control}
        name="provider"
        render={({ field }) => (
          <FormItem>
            <FormLabel>Provider</FormLabel>
            <FormControl>
              {/* Plain buttons, not a Select — Radix's Popper positioning breaks under this app's
                  body.style.zoom font-scale mechanism, same workaround TranslationsPage's app
                  switcher already established. */}
              <div className="flex items-center rounded-md border p-0.5">
                {PROVIDERS.map((option) => (
                  <Button
                    key={option}
                    type="button"
                    size="sm"
                    variant={field.value === option ? "default" : "ghost"}
                    className="h-7 flex-1 px-2.5 text-xs"
                    onClick={() => field.onChange(option)}
                  >
                    {PROVIDER_LABELS[option]}
                  </Button>
                ))}
              </div>
            </FormControl>
            <FormMessage />
          </FormItem>
        )}
      />
      <FormField
        control={form.control}
        name="model"
        render={({ field }) => (
          <FormItem>
            <FormLabel>Model</FormLabel>
            <FormControl>
              <Input placeholder="claude-sonnet-4-5" {...field} />
            </FormControl>
            <FormMessage />
          </FormItem>
        )}
      />
      <FormField
        control={form.control}
        name="maxTokens"
        render={({ field }) => (
          <FormItem>
            <FormLabel>Max tokens</FormLabel>
            <FormControl>
              <Input
                type="number"
                min={1}
                name={field.name}
                ref={field.ref}
                value={field.value}
                onBlur={field.onBlur}
                onChange={(event) => field.onChange(event.target.valueAsNumber || 0)}
              />
            </FormControl>
            <FormMessage />
          </FormItem>
        )}
      />
      <FormField
        control={form.control}
        name="apiUrl"
        render={({ field }) => (
          <FormItem>
            <FormLabel>
              API URL <span className="font-normal text-muted-foreground">(optional)</span>
            </FormLabel>
            <FormControl>
              <Input placeholder="Leave blank for the provider's default endpoint" {...field} />
            </FormControl>
            <FormMessage />
          </FormItem>
        )}
      />
      <FormField
        control={form.control}
        name="apiKey"
        render={({ field }) => (
          <FormItem>
            <FormLabel>API key</FormLabel>
            <FormControl>
              <Input
                type="password"
                autoComplete="off"
                placeholder={isEditing ? (hasApiKey ? "Leave blank to keep the current key" : "Not set") : "sk-…"}
                {...field}
              />
            </FormControl>
            <FormMessage />
          </FormItem>
        )}
      />
    </>
  )
}

function CreateProviderDialog({ application }: { application: string }) {
  const createConfiguration = useCreateAiProviderConfiguration()
  const [open, setOpen] = useState(false)

  const form = useForm<ProviderFormValues>({
    resolver: zodResolver(providerFormSchema),
    defaultValues: { provider: "ANTHROPIC", model: "", maxTokens: 2048, apiUrl: "", apiKey: "" },
  })

  const handleSubmit = form.handleSubmit((values) => {
    createConfiguration.mutate(toRequest(values, application), {
      onSuccess: () => {
        toast.success(`${PROVIDER_LABELS[values.provider]} configuration created`)
        form.reset()
        setOpen(false)
      },
      onError: (error) => toast.error(errorDetail(error, "Could not create configuration")),
    })
  })

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button size="sm">
          <Plus /> New provider
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>New AI provider configuration</DialogTitle>
        </DialogHeader>
        <p className="-mt-2 text-xs text-muted-foreground">
          Creates it for <span className="font-mono">{application}</span>, inactive — the gateway
          only ever calls the one configuration marked Active for that application, so activate it
          from the table once you're ready to switch over. The application can't be changed after
          creation.
        </p>
        <Form {...form}>
          <form onSubmit={handleSubmit} className="space-y-4">
            <ProviderFormFields form={form} isEditing={false} />
            <DialogFooter>
              <Button type="submit" disabled={createConfiguration.isPending}>
                {createConfiguration.isPending ? "Creating…" : "Create configuration"}
              </Button>
            </DialogFooter>
          </form>
        </Form>
      </DialogContent>
    </Dialog>
  )
}

function EditProviderDialog({ configuration }: { configuration: AiProviderConfigurationResponse }) {
  const updateConfiguration = useUpdateAiProviderConfiguration(configuration.id)
  const [open, setOpen] = useState(false)

  const form = useForm<ProviderFormValues>({
    resolver: zodResolver(providerFormSchema),
    defaultValues: {
      provider: configuration.provider,
      model: configuration.model,
      maxTokens: configuration.maxTokens,
      apiUrl: configuration.apiUrl ?? "",
      apiKey: "",
    },
  })

  const handleOpenChange = (nextOpen: boolean) => {
    setOpen(nextOpen)
    if (nextOpen) {
      form.reset({
        provider: configuration.provider,
        model: configuration.model,
        maxTokens: configuration.maxTokens,
        apiUrl: configuration.apiUrl ?? "",
        apiKey: "",
      })
    }
  }

  const handleSubmit = form.handleSubmit((values) => {
    updateConfiguration.mutate(toRequest(values, configuration.application), {
      onSuccess: () => {
        toast.success(`${PROVIDER_LABELS[values.provider]} configuration updated`)
        setOpen(false)
      },
      onError: (error) => toast.error(errorDetail(error, "Could not update configuration")),
    })
  })

  return (
    <Dialog open={open} onOpenChange={handleOpenChange}>
      <DialogTrigger asChild>
        <Button variant="ghost" size="icon-sm">
          <Pencil />
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Edit configuration</DialogTitle>
        </DialogHeader>
        <p className="-mt-2 text-xs text-muted-foreground">
          For <span className="font-mono">{configuration.application}</span> — the application can't
          be changed after creation.
        </p>
        <Form {...form}>
          <form onSubmit={handleSubmit} className="space-y-4">
            <ProviderFormFields form={form} isEditing hasApiKey={configuration.hasApiKey} />
            <DialogFooter>
              <Button type="submit" disabled={updateConfiguration.isPending}>
                {updateConfiguration.isPending ? "Saving…" : "Save changes"}
              </Button>
            </DialogFooter>
          </form>
        </Form>
      </DialogContent>
    </Dialog>
  )
}
