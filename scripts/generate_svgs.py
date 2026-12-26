#!/usr/bin/env python3
"""Generate custom dark-theme SVG profile assets for Bambadkartejas's GitHub README.

Zero third-party dependencies (pure Python stdlib).

Data sources (in priority order):
1. --input-dir with saved JSON snapshots (for offline testing / preview)
2. GitHub GraphQL API when GH_PROFILE_TOKEN / GH_TOKEN is set (includes private
   contributions, exact commit & PR totals when token has read:user/repo scope)
3. Public GitHub REST API + github-contributions-api.jogruber.de (zero-setup fallback)
"""

from __future__ import annotations

import argparse
import datetime as dt
import html
import json
import math
import os
import random
import urllib.error
import urllib.request
from pathlib import Path
from typing import Any

# ---------------------------------------------------------------------------
# Profile Configuration (edit here to customize text, links, or featured work)
# ---------------------------------------------------------------------------

PROFILE = {
    "username": "Bambadkartejas",
    "first_name": "Tejas",
    "last_name_accent": "B",
    "last_name_rest": "ambadkar",
    "tagline": "Java Full Stack Developer / AI Developer / Senior Engineer",
    "pill_primary": "@Bambadkartejas",
    "pill_status": "5+ yrs exp · shipping in public",
    "about_headline": "Turning complex business challenges into scalable full-stack solutions",
    "about_paragraphs": [
        [
            "I'm a Full Stack Developer & Senior Engineer with 5+ years of experience combined across Nagarro and",
            "Tata Consultancy Services (TCS), designing, developing, and maintaining scalable enterprise applications.",
            "My focus is on building systems that are secure, observable, and built to scale — from Java 17 & Spring Boot",
            "microservices to Angular 11 frontend workflows.",
        ],
        [
            "I work across the full application lifecycle: building RESTful & SOAP APIs, migrating legacy monoliths to",
            "microservices, deploying containerized apps in Kubernetes pods, optimizing Oracle SQL & batch-processing",
            "systems, and driving root cause analysis with Datadog, Elasticsearch/ELK Stack, AppDynamics & SolarWinds.",
        ],
    ],
    "about_status_prefix": "Right now:",
    "about_status_highlight_1": "Spring AI, RAG & GenAI",
    "about_status_mid": "— building intelligent backend platforms that leverage",
    "about_status_highlight_2": "LLMs",
    "about_status_suffix": "inside enterprise Java ecosystems.",
    "links": [
        {
            "filename": "link-linkedin.svg",
            "title": "LinkedIn",
            "subtitle": "tejas-bambadkar",
            "url": "https://www.linkedin.com/in/tejas-bambadkar-1225091a0/",
            "icon": "linkedin",
            "accent": "#0ea5e9",
        },
        {
            "filename": "link-email.svg",
            "title": "Email",
            "subtitle": "tejasbambadkar@gmail.com",
            "url": "mailto:tejasbambadkar@gmail.com",
            "icon": "mail",
            "accent": "#a855f7",
        },
        {
            "filename": "link-portfolio.svg",
            "title": "Portfolio",
            "subtitle": "tejas-portfolio",
            "url": "https://github.com/Bambadkartejas/tejas-portfolio",
            "icon": "globe",
            "accent": "#22d3ee",
        },
    ],
    "featured": [
        {
            "filename": "project-1.svg",
            "title": "event-ledger",
            "desc_lines": [
                "Event-driven Java & Spring Boot microservices with",
                "account-service and event-gateway in Docker Compose.",
            ],
            "lang": "Java · Docker",
            "lang_color": "#f89820",
            "cta": "open repo ->",
            "url": "https://github.com/Bambadkartejas/event-ledger",
            "glow_a": "#f59e0b",
            "glow_b": "#7c3aed",
        },
        {
            "filename": "project-2.svg",
            "title": "SPOC Portal",
            "desc_lines": [
                "Centralized stakeholder portal with JWT-secured",
                "Spring Boot REST APIs, JPA & Jenkins CI/CD.",
            ],
            "lang": "Spring Boot",
            "lang_color": "#22d3ee",
            "cta": "live demo ->",
            "url": "https://spocportal.onrender.com/login",
            "glow_a": "#06b6d4",
            "glow_b": "#3b82f6",
        },
        {
            "filename": "project-3.svg",
            "title": "Vulnerability Dashboard",
            "desc_lines": [
                "Security monitoring dashboard consolidating",
                "vulnerability data for proactive risk & compliance.",
            ],
            "lang": "Java · REST",
            "lang_color": "#ef4444",
            "cta": "live demo ->",
            "url": "https://vuldashboard-nv7t.onrender.com/",
            "glow_a": "#f97316",
            "glow_b": "#ec4899",
        },
        {
            "filename": "project-4.svg",
            "title": "InfraHelathCheck",
            "desc_lines": [
                "Automated Linux shell scripts for application &",
                "infrastructure health checks, cutting manual effort.",
            ],
            "lang": "Shell · Linux",
            "lang_color": "#89e051",
            "cta": "open repo ->",
            "url": "https://github.com/Bambadkartejas/InfraHelathCheck",
            "glow_a": "#84cc16",
            "glow_b": "#0d9488",
        },
    ],
}

FONT_SANS = "'Segoe UI', -apple-system, BlinkMacSystemFont, 'Helvetica Neue', Arial, sans-serif"
FONT_MONO = "'JetBrains Mono', 'Cascadia Code', Consolas, 'Liberation Mono', Menlo, monospace"

LANG_COLORS = {
    "Java": "#f89820",
    "HTML": "#e34c26",
    "Shell": "#89e051",
    "Dockerfile": "#384d54",
    "JavaScript": "#f7df1e",
    "TypeScript": "#3178c6",
    "CSS": "#663399",
    "Python": "#3572a5",
    "SQL": "#e38c00",
    "Go": "#00add8",
    "Kotlin": "#a97bff",
    "SCSS": "#c6538c",
    "YAML": "#cb171e",
}


def esc(text: str) -> str:
    return html.escape(str(text), quote=True)


# ---------------------------------------------------------------------------
# Data Fetching
# ---------------------------------------------------------------------------

def http_json(url: str, headers: dict[str, str] | None = None, payload: dict[str, Any] | None = None) -> Any:
    req_headers = {"User-Agent": "Bambadkartejas-Profile-Generator", "Accept": "application/json"}
    if headers:
        req_headers.update(headers)
    data = None
    if payload is not None:
        data = json.dumps(payload).encode("utf-8")
        req_headers["Content-Type"] = "application/json"
    req = urllib.request.Request(url, data=data, headers=req_headers)
    with urllib.request.urlopen(req, timeout=20) as resp:
        return json.loads(resp.read().decode("utf-8"))


def compute_best_streak(days: list[dict[str, Any]]) -> int:
    best = 0
    curr = 0
    for d in days:
        if d.get("count", 0) > 0:
            curr += 1
            if curr > best:
                best = curr
        else:
            curr = 0
    return best


def aggregate_languages(repos: list[dict[str, Any]]) -> list[tuple[str, int, float]]:
    totals: dict[str, int] = {}
    for repo in repos:
        if repo.get("fork"):
            continue
        langs = repo.get("languages") or {}
        for lang, size in langs.items():
            totals[lang] = totals.get(lang, 0) + int(size)
    grand = sum(totals.values())
    if grand == 0:
        return []
    items = sorted(totals.items(), key=lambda kv: kv[1], reverse=True)
    return [(lang, size, (size / grand) * 100.0) for lang, size in items]


def fetch_via_graphql(username: str, token: str) -> dict[str, Any]:
    query = """
    query($login: String!) {
      user(login: $login) {
        repositories(first: 100, ownerAffiliations: OWNER, privacy: PUBLIC) {
          totalCount
          nodes {
            name
            isFork
            stargazerCount
            forkCount
            languages(first: 10, orderBy: {field: SIZE, direction: DESC}) {
              edges {
                size
                node { name }
              }
            }
          }
        }
        contributionsCollection {
          totalCommitContributions
          restrictedContributionsCount
          totalPullRequestContributions
          totalIssueContributions
          contributionCalendar {
            totalContributions
            weeks {
              contributionDays {
                date
                contributionCount
                contributionLevel
              }
            }
          }
        }
      }
    }
    """
    level_map = {
        "NONE": 0,
        "FIRST_QUARTILE": 1,
        "SECOND_QUARTILE": 2,
        "THIRD_QUARTILE": 3,
        "FOURTH_QUARTILE": 4,
    }
    res = http_json(
        "https://api.github.com/graphql",
        headers={"Authorization": f"Bearer {token}"},
        payload={"query": query, "variables": {"login": username}},
    )
    user = res["data"]["user"]
    repo_nodes = user["repositories"]["nodes"]
    repos = []
    for n in repo_nodes:
        langs = {e["node"]["name"]: e["size"] for e in n["languages"]["edges"]}
        repos.append({
            "name": n["name"],
            "fork": n["isFork"],
            "stars": n["stargazerCount"],
            "forks": n["forkCount"],
            "languages": langs,
        })

    cc = user["contributionsCollection"]
    cal = cc["contributionCalendar"]
    days = []
    for w in cal["weeks"]:
        for d in w["contributionDays"]:
            days.append({
                "date": d["date"],
                "count": d["contributionCount"],
                "level": level_map.get(d["contributionLevel"], 0),
            })

    total_contribs = cal["totalContributions"]
    commits = cc["totalCommitContributions"] + cc["restrictedContributionsCount"]
    prs = cc["totalPullRequestContributions"]
    public_repos = user["repositories"]["totalCount"]
    stars = sum(r["stars"] for r in repos)
    forks = sum(r["forks"] for r in repos)

    return {
        "total_contributions": total_contribs,
        "commits": commits,
        "pull_requests": prs,
        "stars": stars,
        "forks": forks,
        "public_repos": public_repos,
        "days": days,
        "languages": aggregate_languages(repos),
        "scope_label": "all",
    }


def fetch_public_fallback(username: str, token: str | None = None) -> dict[str, Any]:
    headers = {"Authorization": f"Bearer {token}"} if token else None
    user = http_json(f"https://api.github.com/users/{username}", headers=headers)
    raw_repos = http_json(f"https://api.github.com/users/{username}/repos?per_page=100", headers=headers)
    repos = []
    for r in raw_repos:
        langs = http_json(r["languages_url"], headers=headers)
        repos.append({
            "name": r["name"],
            "fork": bool(r.get("fork", False)),
            "stars": int(r.get("stargazers_count", 0)),
            "forks": int(r.get("forks_count", 0)),
            "languages": langs,
        })

    contrib_json = http_json(f"https://github-contributions-api.jogruber.de/v4/{username}?y=last")
    days = contrib_json.get("contributions", [])
    total_contribs = int(contrib_json.get("total", {}).get("lastYear", sum(d.get("count", 0) for d in days)))

    # Best-effort public PR count
    prs = 0
    try:
        pr_res = http_json(
            f"https://api.github.com/search/issues?q=author:{username}+type:pr",
            headers=headers,
        )
        prs = int(pr_res.get("total_count", 0))
    except Exception:
        prs = 0

    return {
        "total_contributions": total_contribs,
        "commits": total_contribs,
        "pull_requests": prs,
        "stars": sum(r["stars"] for r in repos),
        "forks": sum(r["forks"] for r in repos),
        "public_repos": int(user.get("public_repos", len(repos))),
        "days": days,
        "languages": aggregate_languages(repos),
        "scope_label": "public",
    }


def load_from_dir(input_dir: Path) -> dict[str, Any]:
    repos = json.loads((input_dir / "repos.json").read_text(encoding="utf-8-sig"))
    contrib_json = json.loads((input_dir / "contribs.json").read_text(encoding="utf-8-sig"))
    days = contrib_json.get("contributions", [])
    total_contribs = int(contrib_json.get("total", {}).get("lastYear", sum(d.get("count", 0) for d in days)))
    return {
        "total_contributions": total_contribs,
        "commits": total_contribs,
        "pull_requests": 0,
        "stars": sum(int(r.get("stars", 0)) for r in repos),
        "forks": sum(int(r.get("forks", 0)) for r in repos),
        "public_repos": len(repos),
        "days": days,
        "languages": aggregate_languages(repos),
        "scope_label": "public",
    }


# ---------------------------------------------------------------------------
# Color helpers
# ---------------------------------------------------------------------------

def lerp(a: float, b: float, t: float) -> float:
    return a + (b - a) * t


def lerp_hex(c1: str, c2: str, t: float) -> str:
    t = max(0.0, min(1.0, t))
    r1, g1, b1 = int(c1[1:3], 16), int(c1[3:5], 16), int(c1[5:7], 16)
    r2, g2, b2 = int(c2[1:3], 16), int(c2[3:5], 16), int(c2[5:7], 16)
    r = int(round(lerp(r1, r2, t)))
    g = int(round(lerp(g1, g2, t)))
    b = int(round(lerp(b1, b2, t)))
    return f"#{r:02x}{g:02x}{b:02x}"


def scale_hex(c: str, factor: float) -> str:
    r = max(0, min(255, int(round(int(c[1:3], 16) * factor))))
    g = max(0, min(255, int(round(int(c[3:5], 16) * factor))))
    b = max(0, min(255, int(round(int(c[5:7], 16) * factor))))
    return f"#{r:02x}{g:02x}{b:02x}"


def spectrum_color(t: float) -> str:
    stops = [
        (0.00, "#a3e635"),  # acid lime
        (0.20, "#d9f93d"),  # yellow-lime
        (0.36, "#f59e0b"),  # amber
        (0.50, "#f43f5e"),  # coral-rose
        (0.66, "#ec4899"),  # hot magenta
        (0.82, "#8b5cf6"),  # violet
        (1.00, "#3b82f6"),  # cobalt blue
    ]
    t = max(0.0, min(1.0, t))
    for i in range(len(stops) - 1):
        t0, c0 = stops[i]
        t1, c1 = stops[i + 1]
        if t0 <= t <= t1:
            return lerp_hex(c0, c1, (t - t0) / (t1 - t0))
    return stops[-1][1]


# ---------------------------------------------------------------------------
# SVG Generators
# ---------------------------------------------------------------------------

def render_hero() -> str:
    p = PROFILE
    first = esc(p["first_name"])
    la = esc(p["last_name_accent"])
    lr = esc(p["last_name_rest"])
    tagline = esc(p["tagline"])
    pill1 = esc(p["pill_primary"])
    pill2 = esc(p["pill_status"])

    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="900" height="252" viewBox="0 0 900 252" fill="none" role="img" aria-label="{first} {la}{lr} hero banner">
  <defs>
    <linearGradient id="bg" x1="0" y1="0" x2="900" y2="252" gradientUnits="userSpaceOnUse">
      <stop offset="0%" stop-color="#0b1128"/>
      <stop offset="50%" stop-color="#111234"/>
      <stop offset="100%" stop-color="#081b29"/>
    </linearGradient>
    <linearGradient id="border" x1="0" y1="0" x2="900" y2="252" gradientUnits="userSpaceOnUse">
      <stop offset="0%" stop-color="#4338ca" stop-opacity="0.7"/>
      <stop offset="50%" stop-color="#334155" stop-opacity="0.6"/>
      <stop offset="100%" stop-color="#0ea5e9" stop-opacity="0.55"/>
    </linearGradient>
    <radialGradient id="glowViolet" cx="44%" cy="18%" r="48%">
      <stop offset="0%" stop-color="#6d28d9" stop-opacity="0.55"/>
      <stop offset="100%" stop-color="#6d28d9" stop-opacity="0"/>
    </radialGradient>
    <radialGradient id="glowLime" cx="30%" cy="108%" r="45%">
      <stop offset="0%" stop-color="#a3e635" stop-opacity="0.34"/>
      <stop offset="50%" stop-color="#0d9488" stop-opacity="0.16"/>
      <stop offset="100%" stop-color="#0d9488" stop-opacity="0"/>
    </radialGradient>
    <radialGradient id="glowOrb" cx="81%" cy="50%" r="28%">
      <stop offset="0%" stop-color="#22d3ee" stop-opacity="0.22"/>
      <stop offset="45%" stop-color="#a3e635" stop-opacity="0.10"/>
      <stop offset="100%" stop-color="#0a0f1f" stop-opacity="0"/>
    </radialGradient>
    <radialGradient id="centerGlow" cx="50%" cy="50%" r="50%">
      <stop offset="0%" stop-color="#d4ff3b" stop-opacity="0.85"/>
      <stop offset="45%" stop-color="#a3e635" stop-opacity="0.22"/>
      <stop offset="100%" stop-color="#a3e635" stop-opacity="0"/>
    </radialGradient>
    <clipPath id="cardClip">
      <rect x="1" y="1" width="898" height="250" rx="16"/>
    </clipPath>
  </defs>

  <g clip-path="url(#cardClip)">
    <rect width="900" height="252" fill="url(#bg)"/>
    <rect width="900" height="252" fill="url(#glowViolet)"/>
    <rect width="900" height="252" fill="url(#glowLime)"/>
    <rect width="900" height="252" fill="url(#glowOrb)"/>

    <!-- Subtle grid dots -->
    <g fill="#94a3b8" fill-opacity="0.07">
      <circle cx="62" cy="40" r="1"/><circle cx="142" cy="40" r="1"/><circle cx="222" cy="40" r="1"/>
      <circle cx="302" cy="40" r="1"/><circle cx="382" cy="40" r="1"/><circle cx="462" cy="40" r="1"/>
      <circle cx="62" cy="120" r="1"/><circle cx="462" cy="120" r="1"/><circle cx="542" cy="120" r="1"/>
      <circle cx="62" cy="200" r="1"/><circle cx="142" cy="200" r="1"/><circle cx="542" cy="200" r="1"/>
    </g>

    <!-- Orbital radar right side -->
    <g transform="translate(730,126)">
      <circle r="118" stroke="#64748b" stroke-opacity="0.16" stroke-width="1"/>
      <circle r="84" stroke="#64748b" stroke-opacity="0.20" stroke-width="1"/>
      <circle r="52" stroke="#38bdf8" stroke-opacity="0.28" stroke-width="1"/>
      <circle r="54" fill="url(#centerGlow)">
        <animate attributeName="opacity" values="0.72;1;0.72" dur="4s" repeatCount="indefinite"/>
      </circle>

      <!-- Rotating orbit 1 -->
      <g>
        <animateTransform attributeName="transform" type="rotate" from="0" to="360" dur="22s" repeatCount="indefinite"/>
        <circle cx="84" cy="0" r="4.5" fill="#d4ff3b"/>
        <circle cx="-84" cy="0" r="3" fill="#38bdf8" fill-opacity="0.85"/>
      </g>
      <!-- Rotating orbit 2 -->
      <g>
        <animateTransform attributeName="transform" type="rotate" from="360" to="0" dur="30s" repeatCount="indefinite"/>
        <circle cx="0" cy="-118" r="3.5" fill="#22d3ee" fill-opacity="0.85"/>
        <circle cx="96" cy="68" r="2.8" fill="#a855f7" fill-opacity="0.85"/>
      </g>
      <!-- Rotating inner dashed ring -->
      <circle r="52" stroke="#a3e635" stroke-opacity="0.38" stroke-width="1.2" stroke-dasharray="6 14">
        <animateTransform attributeName="transform" type="rotate" from="0" to="360" dur="18s" repeatCount="indefinite"/>
      </circle>

      <!-- Center code badge -->
      <circle r="24" fill="#d4ff3b"/>
      <circle r="28" stroke="#d4ff3b" stroke-opacity="0.4" stroke-width="1.2"/>
      <text x="0" y="5" text-anchor="middle" font-family="{FONT_MONO}" font-size="15" font-weight="800" fill="#091020">&lt;/&gt;</text>
    </g>

    <!-- Text content -->
    <g transform="translate(44,0)">
      <text x="0" y="58" font-family="{FONT_MONO}" font-size="14" letter-spacing="0.4">
        <tspan fill="#94a3b8">~ </tspan><tspan fill="#d4ff3b" font-weight="700">$ </tspan><tspan fill="#e2e8f0">whoami</tspan>
      </text>

      <text x="0" y="122" font-family="{FONT_SANS}" font-size="52" font-weight="800" letter-spacing="-1.2">
        <tspan fill="#f8fafc">{first} </tspan><tspan fill="#d4ff3b">{la}</tspan><tspan fill="#f8fafc">{lr}</tspan>
      </text>

      <text x="0" y="158" font-family="{FONT_SANS}" font-size="16" font-weight="400" fill="#cbd5e1">{tagline}</text>

      <!-- Pill 1 -->
      <rect x="0" y="184" width="174" height="32" rx="16" fill="#d4ff3b"/>
      <text x="87" y="205" text-anchor="middle" font-family="{FONT_MONO}" font-size="12.5" font-weight="700" fill="#0a0f1f">{pill1}</text>

      <!-- Pill 2 -->
      <rect x="186" y="184" width="276" height="32" rx="16" fill="#0f172a" fill-opacity="0.72" stroke="#334155" stroke-width="1"/>
      <circle cx="206" cy="200" r="4.5" fill="#34d399">
        <animate attributeName="opacity" values="1;0.35;1" dur="2.2s" repeatCount="indefinite"/>
      </circle>
      <text x="219" y="205" font-family="{FONT_MONO}" font-size="12" fill="#e2e8f0">{pill2}</text>
    </g>
  </g>

  <rect x="1" y="1" width="898" height="250" rx="16" stroke="url(#border)" stroke-width="1.4"/>
</svg>
"""


def render_about() -> str:
    p = PROFILE
    headline = esc(p["about_headline"])
    lines_svg = []
    y = 109
    for pi, para in enumerate(p["about_paragraphs"]):
        for line in para:
            lines_svg.append(
                f'    <text x="44" y="{y}" font-family="{FONT_SANS}" font-size="13.4" fill="#cbd5e1">{esc(line)}</text>'
            )
            y += 20
        if pi < len(p["about_paragraphs"]) - 1:
            y += 10
    status_y = y + 12
    height = status_y + 26
    lines_block = "\n".join(lines_svg)

    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="900" height="{height}" viewBox="0 0 900 {height}" fill="none" role="img" aria-label="About {esc(p['first_name'])}">
  <defs>
    <linearGradient id="abg" x1="0" y1="0" x2="900" y2="{height}" gradientUnits="userSpaceOnUse">
      <stop offset="0%" stop-color="#0b1025"/>
      <stop offset="55%" stop-color="#0d112a"/>
      <stop offset="100%" stop-color="#171133"/>
    </linearGradient>
    <linearGradient id="aborder" x1="0" y1="0" x2="900" y2="{height}" gradientUnits="userSpaceOnUse">
      <stop offset="0%" stop-color="#334155" stop-opacity="0.7"/>
      <stop offset="65%" stop-color="#4338ca" stop-opacity="0.45"/>
      <stop offset="100%" stop-color="#0ea5e9" stop-opacity="0.5"/>
    </linearGradient>
    <radialGradient id="aglow1" cx="76%" cy="22%" r="48%">
      <stop offset="0%" stop-color="#6d28d9" stop-opacity="0.42"/>
      <stop offset="100%" stop-color="#6d28d9" stop-opacity="0"/>
    </radialGradient>
    <radialGradient id="aglow2" cx="12%" cy="100%" r="40%">
      <stop offset="0%" stop-color="#1d4ed8" stop-opacity="0.22"/>
      <stop offset="100%" stop-color="#1d4ed8" stop-opacity="0"/>
    </radialGradient>
    <clipPath id="aclip">
      <rect x="1" y="1" width="898" height="{height - 2}" rx="16"/>
    </clipPath>
  </defs>

  <g clip-path="url(#aclip)">
    <rect width="900" height="{height}" fill="url(#abg)"/>
    <rect width="900" height="{height}" fill="url(#aglow1)"/>
    <rect width="900" height="{height}" fill="url(#aglow2)"/>

    <text x="44" y="36" font-family="{FONT_MONO}" font-size="12" fill="#94a3b8" letter-spacing="0.4">~/about</text>
    <text x="44" y="68" font-family="{FONT_SANS}" font-size="21.5" font-weight="800" fill="#f8fafc" letter-spacing="-0.4">{headline}</text>
    <rect x="44" y="80" width="76" height="3" rx="1.5" fill="#d4ff3b"/>

{lines_block}

    <circle cx="49" cy="{status_y - 4}" r="4" fill="#34d399">
      <animate attributeName="opacity" values="1;0.35;1" dur="2.4s" repeatCount="indefinite"/>
    </circle>
    <text x="61" y="{status_y}" font-family="{FONT_SANS}" font-size="13" fill="#94a3b8">
      <tspan>{esc(p["about_status_prefix"])} </tspan><tspan fill="#f8fafc" font-weight="700">{esc(p["about_status_highlight_1"])}</tspan><tspan> {esc(p["about_status_mid"])} </tspan><tspan fill="#f8fafc" font-weight="700">{esc(p["about_status_highlight_2"])}</tspan><tspan> {esc(p["about_status_suffix"])}</tspan>
    </text>
  </g>

  <rect x="1" y="1" width="898" height="{height - 2}" rx="16" stroke="url(#aborder)" stroke-width="1.3"/>
</svg>
"""


def _link_icon_svg(kind: str, accent: str) -> str:
    if kind == "linkedin":
        return f"""
      <rect x="14" y="15" width="38" height="38" rx="10" fill="{accent}" fill-opacity="0.16" stroke="{accent}" stroke-opacity="0.45" stroke-width="1"/>
      <text x="33" y="40" text-anchor="middle" font-family="{FONT_SANS}" font-size="18" font-weight="800" fill="{accent}">in</text>"""
    if kind == "mail":
        return f"""
      <rect x="14" y="15" width="38" height="38" rx="10" fill="{accent}" fill-opacity="0.16" stroke="{accent}" stroke-opacity="0.45" stroke-width="1"/>
      <rect x="23" y="26" width="20" height="16" rx="3" stroke="{accent}" stroke-width="1.8" fill="none"/>
      <path d="M24 28 L33 35 L42 28" stroke="{accent}" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" fill="none"/>"""
    return f"""
      <rect x="14" y="15" width="38" height="38" rx="10" fill="{accent}" fill-opacity="0.16" stroke="{accent}" stroke-opacity="0.45" stroke-width="1"/>
      <circle cx="33" cy="34" r="9.5" stroke="{accent}" stroke-width="1.7" fill="none"/>
      <ellipse cx="33" cy="34" rx="4.2" ry="9.5" stroke="{accent}" stroke-width="1.4" fill="none"/>
      <line x1="23.8" y1="34" x2="42.2" y2="34" stroke="{accent}" stroke-width="1.4"/>"""


def render_link_card(item: dict[str, str]) -> str:
    title = esc(item["title"])
    subtitle = esc(item["subtitle"])
    accent = item["accent"]
    sub_size = "11.5" if len(item["subtitle"]) > 18 else "13"
    icon_svg = _link_icon_svg(item["icon"], accent)
    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="290" height="68" viewBox="0 0 290 68" fill="none" role="img" aria-label="{title}: {subtitle}">
  <defs>
    <linearGradient id="lbg" x1="0" y1="0" x2="290" y2="68" gradientUnits="userSpaceOnUse">
      <stop offset="0%" stop-color="#0b1025"/>
      <stop offset="100%" stop-color="#121433"/>
    </linearGradient>
    <radialGradient id="lglow" cx="15%" cy="50%" r="55%">
      <stop offset="0%" stop-color="{accent}" stop-opacity="0.16"/>
      <stop offset="100%" stop-color="{accent}" stop-opacity="0"/>
    </radialGradient>
  </defs>
  <rect x="1" y="1" width="288" height="66" rx="13" fill="url(#lbg)" stroke="#263056" stroke-width="1.2"/>
  <rect x="1" y="1" width="288" height="66" rx="13" fill="url(#lglow)"/>
  {icon_svg}
  <text x="64" y="29" font-family="{FONT_MONO}" font-size="10.5" fill="#94a3b8">{title}</text>
  <text x="64" y="47" font-family="{FONT_SANS}" font-size="{sub_size}" font-weight="700" fill="#f8fafc">{subtitle}</text>
  <text x="274" y="39" text-anchor="end" font-family="{FONT_MONO}" font-size="14" font-weight="700" fill="#d4ff3b">-&gt;</text>
</svg>
"""


def render_featured_header() -> str:
    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="900" height="44" viewBox="0 0 900 44" fill="none" role="img" aria-label="Featured work section header">
  <defs>
    <linearGradient id="fhbg" x1="0" y1="0" x2="900" y2="0" gradientUnits="userSpaceOnUse">
      <stop offset="0%" stop-color="#0c122b"/>
      <stop offset="100%" stop-color="#0f1126"/>
    </linearGradient>
  </defs>
  <rect x="1" y="1" width="898" height="42" rx="12" fill="url(#fhbg)" stroke="#263056" stroke-width="1.2"/>
  <rect x="2" y="40" width="440" height="2.5" rx="1.2" fill="#d4ff3b" fill-opacity="0.8"/>
  <text x="26" y="27" font-family="{FONT_MONO}" font-size="12.5" font-weight="600" fill="#cbd5e1">~/featured-work</text>
  <text x="874" y="27" text-anchor="end" font-family="{FONT_MONO}" font-size="11.5" fill="#94a3b8">things I've built and shipped</text>
</svg>
"""


def render_project_card(proj: dict[str, Any]) -> str:
    title = esc(proj["title"])
    d1 = esc(proj["desc_lines"][0])
    d2 = esc(proj["desc_lines"][1])
    lang = esc(proj["lang"])
    lang_color = proj["lang_color"]
    cta = esc(proj["cta"])
    ga = proj["glow_a"]
    gb = proj["glow_b"]

    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="442" height="136" viewBox="0 0 442 136" fill="none" role="img" aria-label="{title}">
  <defs>
    <linearGradient id="pbg" x1="0" y1="0" x2="442" y2="136" gradientUnits="userSpaceOnUse">
      <stop offset="0%" stop-color="#0a1024"/>
      <stop offset="100%" stop-color="#111633"/>
    </linearGradient>
    <radialGradient id="pg1" cx="92%" cy="18%" r="55%">
      <stop offset="0%" stop-color="{ga}" stop-opacity="0.22"/>
      <stop offset="100%" stop-color="{ga}" stop-opacity="0"/>
    </radialGradient>
    <radialGradient id="pg2" cx="12%" cy="95%" r="50%">
      <stop offset="0%" stop-color="{gb}" stop-opacity="0.18"/>
      <stop offset="100%" stop-color="{gb}" stop-opacity="0"/>
    </radialGradient>
    <clipPath id="pclip">
      <rect x="1" y="1" width="440" height="134" rx="14"/>
    </clipPath>
  </defs>
  <g clip-path="url(#pclip)">
    <rect width="442" height="136" fill="url(#pbg)"/>
    <rect width="442" height="136" fill="url(#pg1)"/>
    <rect width="442" height="136" fill="url(#pg2)"/>
    <circle cx="386" cy="24" r="56" fill="#ffffff" fill-opacity="0.025"/>

    <text x="26" y="38" font-family="{FONT_SANS}" font-size="19" font-weight="800" fill="#f8fafc" letter-spacing="-0.3">{title}</text>
    <text x="26" y="64" font-family="{FONT_SANS}" font-size="13" fill="#cbd5e1">{d1}</text>
    <text x="26" y="83" font-family="{FONT_SANS}" font-size="13" fill="#cbd5e1">{d2}</text>

    <line x1="26" y1="100" x2="416" y2="100" stroke="#334155" stroke-opacity="0.5" stroke-width="1"/>
    <circle cx="31" cy="117" r="4.2" fill="{lang_color}"/>
    <text x="42" y="121" font-family="{FONT_MONO}" font-size="11.5" fill="#94a3b8">{lang}</text>
    <text x="416" y="121" text-anchor="end" font-family="{FONT_MONO}" font-size="11.5" font-weight="700" fill="#d4ff3b">{cta}</text>
  </g>
  <rect x="1" y="1" width="440" height="134" rx="14" stroke="#28335c" stroke-width="1.3"/>
</svg>
"""


def render_tools() -> str:
    tools = [
        ("Java", "#f89820", "#1f1308", '<path d="M18 31c4 2 10 2 13 0M17 26c5 2 11 2 14-1M24 14c1 3-3 4-1 7M28 13c1 2-2 3-1 6" stroke="#f89820" stroke-width="2" stroke-linecap="round" fill="none"/><path d="M15 34c5 2.4 13 2.4 18 0" stroke="#5382a1" stroke-width="2" stroke-linecap="round" fill="none"/>'),
        ("Spring Boot", "#6db33f", "#0f1e0e", '<path d="M24 12 L34 18 V30 L24 36 L14 30 V18 Z" stroke="#6db33f" stroke-width="2" fill="#6db33f" fill-opacity="0.18"/><circle cx="24" cy="24" r="4.5" stroke="#6db33f" stroke-width="2" fill="none"/><line x1="24" y1="17" x2="24" y2="21.5" stroke="#6db33f" stroke-width="2.2" stroke-linecap="round"/>'),
        ("Angular", "#dd0031", "#240a11", '<path d="M24 11 L35 15 L33.2 29.5 L24 35 L14.8 29.5 L13 15 Z" fill="#dd0031" fill-opacity="0.24" stroke="#ff4567" stroke-width="1.8"/><path d="M24 16 L18.5 28.5 M24 16 L29.5 28.5 M20.5 25 H27.5" stroke="#ffffff" stroke-width="2" stroke-linecap="round"/>'),
        ("TypeScript", "#3178c6", "#0b1a2e", '<rect x="10" y="10" width="28" height="28" rx="5" fill="#3178c6"/><text x="34" y="33" text-anchor="end" font-family="Arial, sans-serif" font-size="15" font-weight="800" fill="#ffffff">TS</text>'),
        ("JavaScript", "#f7df1e", "#242006", '<rect x="10" y="10" width="28" height="28" rx="5" fill="#f7df1e"/><text x="34" y="33" text-anchor="end" font-family="Arial, sans-serif" font-size="15" font-weight="800" fill="#111827">JS</text>'),
        ("Docker", "#2496ed", "#0a1c2e", '<g fill="#38bdf8"><rect x="15" y="21" width="4" height="3.5" rx="0.6"/><rect x="20" y="21" width="4" height="3.5" rx="0.6"/><rect x="25" y="21" width="4" height="3.5" rx="0.6"/><rect x="20" y="16.5" width="4" height="3.5" rx="0.6"/><rect x="25" y="16.5" width="4" height="3.5" rx="0.6"/><path d="M12 26 H34 C33 32 28 35 21 35 C15 35 12 31.5 12 26 Z"/></g>'),
        ("Kubernetes", "#326ce5", "#0c1732", '<path d="M24 11 L35 16.5 L37.2 28 L29.5 36.2 H18.5 L10.8 28 L13 16.5 Z" fill="#326ce5" fill-opacity="0.28" stroke="#60a5fa" stroke-width="1.7"/><circle cx="24" cy="24.5" r="5" stroke="#ffffff" stroke-width="1.6" fill="none"/><path d="M24 15.5 V20 M24 29 V33.5 M16.5 20.5 L20 22.8 M28 26.2 L31.5 28.5 M31.5 20.5 L28 22.8 M20 26.2 L16.5 28.5" stroke="#ffffff" stroke-width="1.4" stroke-linecap="round"/>'),
        ("Oracle SQL", "#ef4444", "#230c10", '<ellipse cx="24" cy="17" rx="10" ry="4" stroke="#f87171" stroke-width="1.8" fill="#ef4444" fill-opacity="0.2"/><path d="M14 17 V31 C14 33.2 18.5 35 24 35 C29.5 35 34 33.2 34 31 V17" stroke="#f87171" stroke-width="1.8" fill="none"/><path d="M14 24 C14 26.2 18.5 28 24 28 C29.5 28 34 26.2 34 24" stroke="#f87171" stroke-width="1.6" fill="none"/>'),
        ("Elasticsearch / ELK", "#00bfb3", "#071f20", '<path d="M15 20 C16 14 23 12 31 14 C33 15 33 20 29 20 H15 Z" fill="#facc15"/><rect x="13" y="22.5" width="21" height="4" rx="2" fill="#00bfb3"/><path d="M15 29 H29 C33 29 33 34 30 35 C22 37 16 34 15 29 Z" fill="#38bdf8"/>'),
        ("Datadog", "#a855f7", "#1a0f2e", '<path d="M15 16 H33 V32 H15 Z" rx="4" stroke="#c084fc" stroke-width="1.8" fill="#632ca6" fill-opacity="0.35"/><path d="M19 27 L23 22 L26 25 L30 19" stroke="#e9d5ff" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" fill="none"/><circle cx="30" cy="19" r="2" fill="#d4ff3b"/>'),
        ("Jenkins", "#f43f5e", "#251018", '<circle cx="24" cy="21" r="7" fill="#fde68a" fill-opacity="0.85" stroke="#f87171" stroke-width="1.5"/><path d="M18 16 C20 12 28 12 30 16" fill="#334155"/><path d="M16 35 C17 29 31 29 32 35" fill="#d24939" fill-opacity="0.85"/><path d="M21 29 L24 31 L27 29" stroke="#ffffff" stroke-width="1.5" fill="none"/>'),
        ("Linux / Shell", "#89e051", "#101f0c", '<rect x="11" y="13" width="26" height="22" rx="4" stroke="#89e051" stroke-width="1.8" fill="#89e051" fill-opacity="0.14"/><path d="M16.5 20.5 L21.5 24 L16.5 27.5" stroke="#d4ff3b" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" fill="none"/><line x1="23.5" y1="27.5" x2="31" y2="27.5" stroke="#89e051" stroke-width="2" stroke-linecap="round"/>'),
        ("Git", "#f05032", "#24110b", '<g transform="translate(24,24) rotate(45)"><rect x="-10" y="-10" width="20" height="20" rx="3.5" fill="#f05032" fill-opacity="0.24" stroke="#f05032" stroke-width="1.8"/></g><circle cx="24" cy="18" r="2.2" fill="#f8fafc"/><circle cx="24" cy="29.5" r="2.2" fill="#f8fafc"/><circle cx="29.5" cy="24" r="2.2" fill="#f8fafc"/><path d="M24 18 V29.5 M24 20 L29.5 24" stroke="#f8fafc" stroke-width="1.7"/>'),
    ]

    tile_w = 48
    gap = 14
    total_w = len(tools) * tile_w + (len(tools) - 1) * gap
    start_x = (900 - total_w) / 2.0

    icons = []
    for idx, (label, stroke, tint, glyph) in enumerate(tools):
        x = start_x + idx * (tile_w + gap)
        icons.append(f"""    <g transform="translate({x:.1f},50)">
      <title>{esc(label)}</title>
      <rect width="48" height="48" rx="11" fill="{tint}" stroke="{stroke}" stroke-opacity="0.38" stroke-width="1.2"/>
      {glyph}
    </g>""")
    icons_svg = "\n".join(icons)

    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="900" height="118" viewBox="0 0 900 118" fill="none" role="img" aria-label="Tools and technologies">
  <defs>
    <linearGradient id="tbg" x1="0" y1="0" x2="900" y2="118" gradientUnits="userSpaceOnUse">
      <stop offset="0%" stop-color="#0b1025"/>
      <stop offset="50%" stop-color="#0e122b"/>
      <stop offset="100%" stop-color="#0b132b"/>
    </linearGradient>
    <radialGradient id="tglow" cx="50%" cy="60%" r="55%">
      <stop offset="0%" stop-color="#3b82f6" stop-opacity="0.14"/>
      <stop offset="100%" stop-color="#3b82f6" stop-opacity="0"/>
    </radialGradient>
  </defs>
  <rect x="1" y="1" width="898" height="116" rx="16" fill="url(#tbg)" stroke="#263056" stroke-width="1.3"/>
  <rect x="1" y="1" width="898" height="116" rx="16" fill="url(#tglow)"/>
  <text x="32" y="30" font-family="{FONT_MONO}" font-size="12" fill="#94a3b8">~/tools</text>
  <text x="868" y="30" text-anchor="end" font-family="{FONT_MONO}" font-size="11.5" fill="#94a3b8">what I build with</text>
{icons_svg}
</svg>
"""


def _iso_bar(x: float, y: float, w: float, d: float, h: float, color: str, active: bool) -> str:
    # Isometric projection unit offsets
    dx = w * 0.5
    dy = w * 0.27
    ddx = d * 0.5
    ddy = d * 0.27

    top_color = scale_hex(color, 1.18) if active else "#17203a"
    left_color = color if active else "#11182f"
    right_color = scale_hex(color, 0.72) if active else "#0c1224"
    stroke_col = scale_hex(color, 1.32) if active else "#233055"
    stroke_op = "0.55" if active else "0.45"

    # Base diamond corners: back(p0), right(p1), front(p2), left(p3)
    p0 = (x, y)
    p1 = (x + dx, y + dy)
    p2 = (x + dx - ddx, y + dy + ddy)
    p3 = (x - ddx, y + ddy)

    # Top diamond shifted up by h
    t0 = (p0[0], p0[1] - h)
    t1 = (p1[0], p1[1] - h)
    t2 = (p2[0], p2[1] - h)
    t3 = (p3[0], p3[1] - h)

    def pts(coords: list[tuple[float, float]]) -> str:
        return " ".join(f"{cx:.1f},{cy:.1f}" for cx, cy in coords)

    return (
        f'<polygon points="{pts([t3, t2, p2, p3])}" fill="{left_color}" stroke="{stroke_col}" stroke-opacity="{stroke_op}" stroke-width="0.4"/>'
        f'<polygon points="{pts([t2, t1, p1, p2])}" fill="{right_color}" stroke="{stroke_col}" stroke-opacity="{stroke_op}" stroke-width="0.4"/>'
        f'<polygon points="{pts([t0, t1, t2, t3])}" fill="{top_color}" stroke="{stroke_col}" stroke-opacity="{stroke_op}" stroke-width="0.4"/>'
    )


def _donut_arc(cx: float, cy: float, r_outer: float, r_inner: float, start_deg: float, end_deg: float, color: str) -> str:
    # Gap between slices when multiple
    span = end_deg - start_deg
    if span >= 359.5:
        return (
            f'<circle cx="{cx:.1f}" cy="{cy:.1f}" r="{(r_outer + r_inner) / 2:.1f}" '
            f'fill="none" stroke="{color}" stroke-width="{r_outer - r_inner:.1f}"/>'
        )
    a0 = math.radians(start_deg - 90)
    a1 = math.radians(end_deg - 90)
    large = 1 if span > 180 else 0

    ox0, oy0 = cx + r_outer * math.cos(a0), cy + r_outer * math.sin(a0)
    ox1, oy1 = cx + r_outer * math.cos(a1), cy + r_outer * math.sin(a1)
    ix1, iy1 = cx + r_inner * math.cos(a1), cy + r_inner * math.sin(a1)
    ix0, iy0 = cx + r_inner * math.cos(a0), cy + r_inner * math.sin(a0)

    d = (
        f"M {ox0:.2f} {oy0:.2f} "
        f"A {r_outer:.2f} {r_outer:.2f} 0 {large} 1 {ox1:.2f} {oy1:.2f} "
        f"L {ix1:.2f} {iy1:.2f} "
        f"A {r_inner:.2f} {r_inner:.2f} 0 {large} 0 {ix0:.2f} {iy0:.2f} Z"
    )
    return f'<path d="{d}" fill="{color}"/>'


def render_year_in_code(stats: dict[str, Any]) -> str:
    days = stats["days"]
    total = int(stats["total_contributions"])
    commits = int(stats["commits"])
    prs = int(stats["pull_requests"])
    stars = int(stats["stars"])
    forks = int(stats["forks"])
    public_repos = int(stats["public_repos"])
    best_streak = compute_best_streak(days)
    active_days = sum(1 for d in days if d.get("count", 0) > 0)
    scope = stats.get("scope_label", "public")
    sub_label = "contributions in the last 12 months" if scope == "all" else "public contributions (last 12 months)"

    # Starfield (deterministic seed so diffs stay minimal!)
    rng = random.Random(42)
    star_elems = []
    for _ in range(95):
        sx = rng.uniform(14, 886)
        sy = rng.uniform(14, 456)
        sr = rng.choice([0.6, 0.8, 1.0, 1.35])
        op = rng.uniform(0.18, 0.72)
        star_elems.append(f'<circle cx="{sx:.1f}" cy="{sy:.1f}" r="{sr}" fill="#e2e8f0" fill-opacity="{op:.2f}"/>')
    stars_svg = "\n    ".join(star_elems)

    # Group days into weeks (pad up to 52 weeks x 7 days)
    recent_days = days[-364:]
    max_count = max((d.get("count", 0) for d in recent_days), default=1) or 1
    weeks: list[list[dict[str, Any]]] = []
    for i in range(0, len(recent_days), 7):
        weeks.append(recent_days[i : i + 7])
    num_weeks = max(len(weeks), 1)

    # Isometric grid positioned nicely from top-left toward bottom-center
    origin_x = 114.0
    origin_y = 166.0
    step_wx = 8.4
    step_wy = 4.5
    step_dx = -8.4
    step_dy = 4.5
    bar_w = 11.4
    bar_d = 11.4

    bars_svg = []
    # Draw back-to-front painter's order (week increasing, day increasing)
    for wi, week in enumerate(weeks):
        t = wi / max(num_weeks - 1, 1)
        col = spectrum_color(t)
        for di, day in enumerate(week):
            cnt = int(day.get("count", 0))
            x = origin_x + wi * step_wx + di * step_dx
            y = origin_y + wi * step_wy + di * step_dy
            if cnt > 0:
                norm = cnt / max_count
                h = 18.0 + (norm ** 0.75) * 68.0
                bars_svg.append(_iso_bar(x, y, bar_w, bar_d, h, col, True))
            else:
                # Subtle textured base tile
                bars_svg.append(_iso_bar(x, y, bar_w, bar_d, 2.4, col, False))
    skyline_svg = "\n      ".join(bars_svg)

    # 2x3 Stats Grid (right side)
    stat_cards = [
        ("commits", f"{commits:,}", "12 months", "#d4ff3b"),
        ("pull requests", f"{prs:,}", "12 months", "#f8fafc"),
        ("stars earned", f"{stars:,}", "all repos", "#f8fafc"),
        ("forks", f"{forks:,}", "all repos", "#f8fafc"),
        ("public repos", f"{public_repos:,}", "owned", "#f8fafc"),
        ("best streak", f"{best_streak:,}", "days in a row", "#f8fafc"),
    ]
    stat_svgs = []
    for i, (label, val, foot, vcolor) in enumerate(stat_cards):
        col_i = i % 2
        row_i = i // 2
        sx = 602 + col_i * 136
        sy = 64 + row_i * 74
        stat_svgs.append(f"""    <g transform="translate({sx},{sy})">
      <rect width="124" height="64" rx="10" fill="#0d132b" fill-opacity="0.82" stroke="#28335c" stroke-width="1"/>
      <text x="12" y="19" font-family="{FONT_MONO}" font-size="10.2" fill="#94a3b8">{esc(label)}</text>
      <text x="12" y="42" font-family="{FONT_SANS}" font-size="22" font-weight="800" fill="{vcolor}">{esc(val)}</text>
      <text x="12" y="56" font-family="{FONT_MONO}" font-size="9.2" fill="#64748b">{esc(foot)}</text>
    </g>""")
    stats_block = "\n".join(stat_svgs)

    # Donut Chart (Top languages by code size)
    langs = stats.get("languages", [])
    top_langs = langs[:5]
    cx, cy = 656.0, 386.0
    donut_segs = []
    legend_rows = []
    if top_langs:
        shown_pct_sum = sum(pct for _, _, pct in top_langs)
        scale = 100.0 / shown_pct_sum if shown_pct_sum > 0 else 1.0
        angle = 0.0
        for idx, (lang, _, pct) in enumerate(top_langs):
            span = pct * scale * 3.6
            color = LANG_COLORS.get(lang, "#94a3b8")
            gap = 2.0 if len(top_langs) > 1 else 0.0
            donut_segs.append(_donut_arc(cx, cy, 44, 30, angle + gap / 2, angle + span - gap / 2, color))
            angle += span

            ly = 354 + idx * 17
            legend_rows.append(
                f'    <circle cx="722" cy="{ly - 3.5}" r="3.5" fill="{color}"/>'
                f'    <text x="732" y="{ly}" font-family="{FONT_MONO}" font-size="10.5" fill="#e2e8f0">{esc(lang)}</text>'
                f'    <text x="862" y="{ly}" text-anchor="end" font-family="{FONT_MONO}" font-size="10.5" fill="#94a3b8">{pct:.1f}%</text>'
            )
    else:
        donut_segs.append(_donut_arc(cx, cy, 44, 30, 0, 360, "#334155"))

    donut_svg = "\n      ".join(donut_segs)
    legend_svg = "\n".join(legend_rows)
    lang_count = len(langs)
    updated_str = dt.datetime.now(dt.timezone.utc).strftime("%d %b %Y")

    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="900" height="476" viewBox="0 0 900 476" fill="none" role="img" aria-label="Year in code contribution skyline and stats">
  <defs>
    <linearGradient id="ybg" x1="0" y1="0" x2="900" y2="476" gradientUnits="userSpaceOnUse">
      <stop offset="0%" stop-color="#050814"/>
      <stop offset="52%" stop-color="#090e22"/>
      <stop offset="100%" stop-color="#0b1026"/>
    </linearGradient>
    <radialGradient id="yneb1" cx="28%" cy="46%" r="42%">
      <stop offset="0%" stop-color="#4c1d95" stop-opacity="0.28"/>
      <stop offset="100%" stop-color="#4c1d95" stop-opacity="0"/>
    </radialGradient>
    <radialGradient id="yneb2" cx="44%" cy="62%" r="36%">
      <stop offset="0%" stop-color="#be185d" stop-opacity="0.22"/>
      <stop offset="100%" stop-color="#be185d" stop-opacity="0"/>
    </radialGradient>
    <radialGradient id="yneb3" cx="20%" cy="32%" r="28%">
      <stop offset="0%" stop-color="#84cc16" stop-opacity="0.14"/>
      <stop offset="100%" stop-color="#84cc16" stop-opacity="0"/>
    </radialGradient>
    <linearGradient id="meteor" x1="0" y1="0" x2="1" y2="0.4">
      <stop offset="0%" stop-color="#ffffff" stop-opacity="0"/>
      <stop offset="100%" stop-color="#e0f2fe" stop-opacity="0.9"/>
    </linearGradient>
    <clipPath id="yclip">
      <rect x="1" y="1" width="898" height="474" rx="16"/>
    </clipPath>
  </defs>

  <g clip-path="url(#yclip)">
    <rect width="900" height="476" fill="url(#ybg)"/>
    <rect width="900" height="476" fill="url(#yneb1)"/>
    <rect width="900" height="476" fill="url(#yneb2)"/>
    <rect width="900" height="476" fill="url(#yneb3)"/>

    <!-- Starfield -->
    {stars_svg}

    <!-- Subtle shooting star -->
    <line x1="395" y1="92" x2="458" y2="112" stroke="url(#meteor)" stroke-width="1.4" stroke-linecap="round"/>
    <circle cx="458" cy="112" r="1.8" fill="#f0f9ff"/>
    <line x1="185" y1="330" x2="225" y2="342" stroke="url(#meteor)" stroke-width="1" stroke-linecap="round" opacity="0.65"/>

    <!-- Header -->
    <text x="36" y="36" font-family="{FONT_MONO}" font-size="12" fill="#94a3b8">~/year-in-code</text>
    <text x="36" y="76" font-family="{FONT_SANS}" font-size="38" font-weight="800" fill="#f8fafc" letter-spacing="-0.8">{total:,}</text>
    <text x="36" y="96" font-family="{FONT_MONO}" font-size="11.2" fill="#94a3b8">{esc(sub_label)} · {active_days} active days</text>

    <!-- 3D Isometric Skyline -->
    <g>
      {skyline_svg}
    </g>

    <!-- Stats Grid (2x3) -->
{stats_block}

    <!-- Top Languages Card -->
    <text x="604" y="316" font-family="{FONT_SANS}" font-size="13.5" font-weight="700" fill="#f8fafc">Top languages</text>
    <text x="862" y="316" text-anchor="end" font-family="{FONT_MONO}" font-size="10" fill="#64748b">by code size</text>
    <line x1="604" y1="325" x2="862" y2="325" stroke="#28335c" stroke-width="1"/>

    <g>
      {donut_svg}
      <text x="{cx:.1f}" y="{cy + 1:.1f}" text-anchor="middle" font-family="{FONT_SANS}" font-size="18" font-weight="800" fill="#f8fafc">{lang_count}</text>
      <text x="{cx:.1f}" y="{cy + 13:.1f}" text-anchor="middle" font-family="{FONT_MONO}" font-size="7.4" fill="#94a3b8">languages</text>
    </g>
{legend_svg}

    <!-- Footer caption -->
    <text x="36" y="454" font-family="{FONT_MONO}" font-size="10" fill="#64748b">one building per day · taller = more contributions · updated {updated_str}</text>
  </g>

  <rect x="1" y="1" width="898" height="474" rx="16" stroke="#28335c" stroke-width="1.3"/>
</svg>
"""


def render_fish_tank(stats: dict[str, Any]) -> str:
    days = stats["days"][-371:]
    total = int(stats["total_contributions"])
    active_days = sum(1 for d in days if d.get("count", 0) > 0)
    empty_days = max(len(days) - active_days, 0)

    # 53 columns x 7 rows
    cols = 53
    rows = 7
    pitch_x = 15.6
    pitch_y = 14.5
    grid_w = cols * pitch_x
    grid_x = (900 - grid_w) / 2.0 + 3.0
    grid_y = 52.0

    level_colors = {
        1: "#4d7c0f",
        2: "#84cc16",
        3: "#a3e635",
        4: "#d9f93d",
    }

    cells_svg = []
    for idx, d in enumerate(days):
        wi = idx // 7
        di = idx % 7
        if wi >= cols:
            break
        cx = grid_x + wi * pitch_x
        cy = grid_y + di * pitch_y
        cnt = int(d.get("count", 0))
        lvl = int(d.get("level", 0))
        if cnt > 0:
            color = level_colors.get(lvl, "#a3e635")
            cells_svg.append(
                f'<rect x="{cx:.1f}" y="{cy:.1f}" width="11" height="11" rx="2.4" fill="{color}">'
                f'<title>{esc(d.get("date",""))}: {cnt} contribution(s)</title></rect>'
            )
        else:
            # Tiny dot representing "fish food" — gently dims as the fish swims past
            delay = f"{(wi / cols) * 14.0:.2f}s"
            cells_svg.append(
                f'<circle cx="{cx + 5.5:.1f}" cy="{cy + 5.5:.1f}" r="1.9" fill="#93c5fd" fill-opacity="0.45">'
                f'<animate attributeName="fill-opacity" values="0.48;0.48;0.08;0.08;0.48" keyTimes="0;0.1;0.18;0.88;1" dur="14s" begin="{delay}" repeatCount="indefinite"/></circle>'
            )

    grid_svg = "\n    ".join(cells_svg)

    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="900" height="196" viewBox="0 0 900 196" fill="none" role="img" aria-label="Animated fish tank contribution graph">
  <defs>
    <linearGradient id="ftbg" x1="0" y1="0" x2="900" y2="196" gradientUnits="userSpaceOnUse">
      <stop offset="0%" stop-color="#071226"/>
      <stop offset="50%" stop-color="#0b1530"/>
      <stop offset="100%" stop-color="#091326"/>
    </linearGradient>
    <radialGradient id="ftglow" cx="15%" cy="50%" r="45%">
      <stop offset="0%" stop-color="#0ea5e9" stop-opacity="0.16"/>
      <stop offset="100%" stop-color="#0ea5e9" stop-opacity="0"/>
    </radialGradient>
    <radialGradient id="ftglow2" cx="85%" cy="50%" r="42%">
      <stop offset="0%" stop-color="#a3e635" stop-opacity="0.10"/>
      <stop offset="100%" stop-color="#a3e635" stop-opacity="0"/>
    </radialGradient>
    <clipPath id="ftclip">
      <rect x="1" y="1" width="898" height="194" rx="16"/>
    </clipPath>
  </defs>

  <g clip-path="url(#ftclip)">
    <rect width="900" height="196" fill="url(#ftbg)"/>
    <rect width="900" height="196" fill="url(#ftglow)"/>
    <rect width="900" height="196" fill="url(#ftglow2)"/>

    <text x="34" y="32" font-family="{FONT_MONO}" font-size="12" fill="#94a3b8">~/fish-tank</text>
    <text x="866" y="32" text-anchor="end" font-family="{FONT_MONO}" font-size="11.2" fill="#94a3b8">the fish only eats empty days · commits stay.</text>

    <!-- Contribution Grid -->
    {grid_svg}

    <!-- Animated Clownfish -->
    <g>
      <animateMotion dur="14s" repeatCount="indefinite" path="M 48 118 Q 220 74 395 112 T 740 88 T 868 124" rotate="auto"/>
      <!-- Bubble trail -->
      <circle cx="-18" cy="-4" r="2.2" fill="#7dd3fc" fill-opacity="0.55">
        <animate attributeName="opacity" values="0.65;0.1;0.65" dur="1.6s" repeatCount="indefinite"/>
      </circle>
      <circle cx="-26" cy="2" r="1.4" fill="#bae6fd" fill-opacity="0.45">
        <animate attributeName="opacity" values="0.2;0.7;0.2" dur="1.9s" repeatCount="indefinite"/>
      </circle>
      <!-- Tail -->
      <path d="M -8 0 L -16 -6.5 L -14 0 L -16 6.5 Z" fill="#f97316" stroke="#fed7aa" stroke-width="0.6">
        <animateTransform attributeName="transform" type="rotate" values="-12 -8 0;12 -8 0;-12 -8 0" dur="0.45s" repeatCount="indefinite"/>
      </path>
      <!-- Body -->
      <ellipse cx="0" cy="0" rx="10.5" ry="6.8" fill="#fb923c" stroke="#ea580c" stroke-width="0.8"/>
      <!-- White stripes -->
      <path d="M -2.5 -6.3 C -0.5 -2 -0.5 2 -2.5 6.3" stroke="#fff7ed" stroke-width="2.4" fill="none"/>
      <path d="M 3.2 -5.5 C 4.5 -2 4.5 2 3.2 5.5" stroke="#fff7ed" stroke-width="1.9" fill="none"/>
      <!-- Dorsal fin -->
      <path d="M -4 -6 Q 0 -10 4 -5.8" fill="#f97316"/>
      <!-- Eye -->
      <circle cx="6.2" cy="-1.6" r="1.5" fill="#0f172a"/>
      <circle cx="6.7" cy="-2.1" r="0.5" fill="#ffffff"/>
    </g>

    <text x="34" y="176" font-family="{FONT_MONO}" font-size="10.5" fill="#94a3b8">{active_days} active days · {total:,} contributions · {empty_days} empty days of fish food</text>
  </g>

  <rect x="1" y="1" width="898" height="194" rx="16" stroke="#263056" stroke-width="1.3"/>
</svg>
"""


# ---------------------------------------------------------------------------
# Entrypoint
# ---------------------------------------------------------------------------

def main() -> None:
    parser = argparse.ArgumentParser(description="Generate GitHub profile SVG assets.")
    parser.add_argument("--out-dir", default="assets", help="Output directory for SVG files")
    parser.add_argument("--input-dir", default=None, help="Optional dir with repos.json & contribs.json for offline mode")
    args = parser.parse_args()

    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)

    username = PROFILE["username"]
    token = os.environ.get("GH_PROFILE_TOKEN") or os.environ.get("GH_TOKEN") or os.environ.get("GITHUB_TOKEN")

    if args.input_dir:
        stats = load_from_dir(Path(args.input_dir))
    else:
        stats = None
        if token:
            try:
                stats = fetch_via_graphql(username, token)
                print(f"Fetched via GraphQL API ({stats['scope_label']} contributions: {stats['total_contributions']})")
            except Exception as exc:
                print(f"GraphQL fetch failed ({exc}); falling back to public API.")
        if stats is None:
            stats = fetch_public_fallback(username, token)
            print(f"Fetched via public API (public contributions: {stats['total_contributions']})")

    files = {
        "hero.svg": render_hero(),
        "about.svg": render_about(),
        "featured-header.svg": render_featured_header(),
        "tools.svg": render_tools(),
        "year-in-code.svg": render_year_in_code(stats),
        "fish-tank.svg": render_fish_tank(stats),
    }

    for link in PROFILE["links"]:
        files[link["filename"]] = render_link_card(link)
    for proj in PROFILE["featured"]:
        files[proj["filename"]] = render_project_card(proj)

    for name, content in files.items():
        path = out_dir / name
        path.write_text(content, encoding="utf-8")
        print(f"Wrote {path}")


if __name__ == "__main__":
    main()
