{{/*
Common labels shared by every workload.
*/}}
{{- define "equitrack.labels" -}}
app.kubernetes.io/name: {{ .name }}
app.kubernetes.io/instance: {{ .root.Release.Name }}
app.kubernetes.io/part-of: equitrack
app.kubernetes.io/managed-by: {{ .root.Release.Service }}
{{- end }}

{{/*
Selector labels.
*/}}
{{- define "equitrack.selector" -}}
app.kubernetes.io/name: {{ .name }}
app.kubernetes.io/instance: {{ .root.Release.Name }}
{{- end }}

{{/*
Image reference: registry/name:tag with per-service override fallback.
*/}}
{{- define "equitrack.image" -}}
{{- $svc := index .root.Values.services .name -}}
{{- $tag := default .root.Values.global.image.tag (default "" $svc.imageTag) -}}
{{- printf "%s/%s:%s" .root.Values.global.image.registry .name $tag -}}
{{- end }}

{{/*
Vault Agent annotations: render PEM + DB creds into /vault/secrets/.
Overridable per service via `services.<name>.vault.templates`.
*/}}
{{- define "equitrack.vaultAnnotations" -}}
{{- if .root.Values.vault.injector.enabled }}
vault.hashicorp.com/agent-inject: "true"
vault.hashicorp.com/role: {{ .name | quote }}
{{- /* DB creds rendered as Spring env: */ -}}
{{- $dbRole := printf "equitrack-%s" (trimSuffix "-service" .name) }}
vault.hashicorp.com/agent-inject-secret-db.env: {{ printf "database/creds/%s" $dbRole | quote }}
vault.hashicorp.com/agent-inject-template-db.env: |
  {{`{{ with secret "`}}{{ printf "database/creds/%s" $dbRole }}{{`" }}`}}
  POSTGRES_USER={{`{{ .Data.username }}`}}
  POSTGRES_PASSWORD={{`{{ .Data.password }}`}}
  {{`{{ end }}`}}
{{- if eq .name "auth-service" }}
vault.hashicorp.com/agent-inject-secret-jwt-private.pem: "secret/data/equitrack/jwt/signing"
vault.hashicorp.com/agent-inject-template-jwt-private.pem: |
  {{`{{ with secret "secret/data/equitrack/jwt/signing" }}{{ .Data.data.private_pem }}{{ end }}`}}
vault.hashicorp.com/agent-inject-secret-jwt-public.pem: "secret/data/equitrack/jwt/signing"
vault.hashicorp.com/agent-inject-template-jwt-public.pem: |
  {{`{{ with secret "secret/data/equitrack/jwt/signing" }}{{ .Data.data.public_pem }}{{ end }}`}}
{{- end }}
{{- end }}
{{- end }}
