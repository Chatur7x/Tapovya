"""Pydantic request/response models. This file IS the API contract (docs/openapi.json is generated from it)."""

from __future__ import annotations

from datetime import datetime
from typing import Literal

from pydantic import BaseModel, ConfigDict, EmailStr, Field

# ---------------------------------------------------------------- shared


class ORMModel(BaseModel):
    model_config = ConfigDict(from_attributes=True)


class Page(BaseModel):
    items: list
    next_cursor: str | None = None


class ErrorBody(BaseModel):
    code: str
    message: str
    trace_id: str | None = None
    details: dict | None = None


class ErrorEnvelope(BaseModel):
    error: ErrorBody


# ---------------------------------------------------------------- auth


class RegisterIn(BaseModel):
    email: EmailStr
    password: str = Field(min_length=8, max_length=128)
    display_name: str | None = Field(default=None, max_length=80)


class LoginIn(BaseModel):
    email: EmailStr
    password: str = Field(min_length=1, max_length=128)


class TokenOut(BaseModel):
    token: str
    token_expires_at: datetime
    user_id: str
    email: str


class MeOut(BaseModel):
    user_id: str
    email: str
    display_name: str


# ---------------------------------------------------------------- profile / prefs / consents


class ProfileOut(ORMModel):
    display_name: str = "Athlete"
    sex: str | None = None
    birth_year: int | None = None
    height_cm: float | None = None
    weight_kg: float | None = None
    experience_level: str = "beginner"
    units: str = "metric"


class ProfileIn(BaseModel):
    display_name: str | None = Field(default=None, max_length=80)
    sex: Literal["male", "female", "other", "undisclosed"] | None = None
    birth_year: int | None = Field(default=None, ge=1930, le=2025)
    height_cm: float | None = Field(default=None, gt=80, lt=260)
    weight_kg: float | None = Field(default=None, gt=25, lt=400)
    experience_level: Literal["beginner", "intermediate", "advanced"] | None = None
    units: Literal["metric", "imperial"] | None = None


GoalsList = list[
    Literal["strength", "conditioning", "mobility", "body_composition", "general_wellness", "martial_arts"]
]
DietList = list[
    Literal["vegetarian", "vegan", "eggetarian", "pescatarian", "no_restrictions", "high_protein", "low_sugar"]
]
AllergyList = list[
    Literal[
        "milk",
        "eggs",
        "peanuts",
        "tree_nuts",
        "soy",
        "wheat_gluten",
        "fish",
        "shellfish",
        "sesame",
        "mustard",
        "coconut",
    ]
]
EquipmentList = list[
    Literal["bodyweight", "dumbbells", "kettlebell", "resistance_bands", "pull_up_bar", "bench", "full_gym", "mat"]
]


class PreferencesOut(ORMModel):
    goals: GoalsList = []
    activity_level: Literal["sedentary", "light", "moderate", "active", "athlete"] = "moderate"
    dietary_prefs: DietList = []
    allergies: AllergyList = []
    equipment: EquipmentList = []
    region: str = "global"
    notifications_enabled: bool = True
    cloud_image_consent: bool = False


class PreferencesIn(BaseModel):
    goals: GoalsList | None = None
    activity_level: Literal["sedentary", "light", "moderate", "active", "athlete"] | None = None
    dietary_prefs: DietList | None = None
    allergies: AllergyList | None = None
    equipment: EquipmentList | None = None
    region: str | None = Field(default=None, max_length=40)
    notifications_enabled: bool | None = None
    cloud_image_consent: bool | None = None


class ConsentOut(ORMModel):
    kind: str
    granted: bool
    text_version: str
    updated_at: datetime


class ConsentIn(BaseModel):
    kind: Literal["camera_use", "media_storage_local", "cloud_image_analysis", "health_connect", "notifications"]
    granted: bool


# ---------------------------------------------------------------- training


class ExerciseOut(ORMModel):
    id: str
    name: str
    modes: list[str]
    equipment: str
    muscle_groups: list[str]
    met: float
    instructions: str
    pose_supported: bool


class TemplateBlock(BaseModel):
    exercise_id: str
    sets: int = Field(ge=1, le=12)
    reps: str  # "8-10" or "60s" or "5x"
    rest_sec: int = Field(default=90, ge=15, le=600)
    rpe_target: float | None = Field(default=None, ge=1, le=10)


class TemplateOut(ORMModel):
    id: str
    name: str
    mode: str
    goal: str
    days_per_week: int
    blocks: list[TemplateBlock]


class SessionIn(BaseModel):
    """Client-generated UUID makes POST idempotent: re-sending the same id updates, never duplicates."""

    id: str | None = None
    template_id: str | None = None
    mode: Literal["gym", "home", "calisthenics", "martial_arts"]
    title: str = Field(default="Workout", max_length=120)
    started_at: datetime
    ended_at: datetime | None = None
    status: Literal["planned", "active", "completed", "abandoned"] = "active"
    notes: str | None = None
    total_volume_kg: float = Field(default=0, ge=0, le=1_000_000)
    duration_min: float = Field(default=0, ge=0, le=1440)
    energy_kcal_low: float | None = Field(default=None, ge=0, le=10000)
    energy_kcal_high: float | None = Field(default=None, ge=0, le=10000)
    avg_rpe: float | None = Field(default=None, ge=1, le=10)


class SessionOut(ORMModel):
    id: str
    template_id: str | None
    mode: str
    title: str
    started_at: datetime
    ended_at: datetime | None
    status: str
    notes: str | None
    total_volume_kg: float
    duration_min: float
    energy_kcal_low: float | None
    energy_kcal_high: float | None
    avg_rpe: float | None
    updated_at: datetime


class SessionPatch(BaseModel):
    """Partial update for in-progress sessions (pause/resume/finish)."""

    ended_at: datetime | None = None
    status: Literal["planned", "active", "completed", "abandoned"] | None = None
    notes: str | None = None
    total_volume_kg: float | None = Field(default=None, ge=0, le=1_000_000)
    duration_min: float | None = Field(default=None, ge=0, le=1440)
    energy_kcal_low: float | None = Field(default=None, ge=0, le=10000)
    energy_kcal_high: float | None = Field(default=None, ge=0, le=10000)
    avg_rpe: float | None = Field(default=None, ge=1, le=10)


class SetIn(BaseModel):
    id: str | None = None
    session_id: str
    exercise_id: str
    set_index: int = Field(ge=0, le=200)
    reps: int = Field(ge=0, le=1000)
    load_kg: float = Field(default=0, ge=0, le=600)
    rpe: float | None = Field(default=None, ge=1, le=10)
    rest_sec: int = Field(default=90, ge=0, le=1800)
    completed_at: datetime | None = None
    source: Literal["manual", "camera_observed"] = "manual"


class SetOut(ORMModel):
    id: str
    session_id: str
    exercise_id: str
    set_index: int
    reps: int
    load_kg: float
    rpe: float | None
    rest_sec: int
    completed_at: datetime | None
    source: str


class MovementObservationIn(BaseModel):
    id: str | None = None
    session_id: str
    exercise_id: str
    rep_count: int = Field(ge=0, le=10000)
    confidence: float = Field(ge=0, le=1)
    method: Literal["pose_angle", "manual"] = "pose_angle"
    duration_s: float | None = Field(default=None, ge=0, le=86400)
    notes: str | None = None


class MovementObservationOut(ORMModel):
    id: str
    session_id: str
    exercise_id: str
    rep_count: int
    confidence: float
    method: str
    duration_s: float | None
    notes: str | None


# ---------------------------------------------------------------- meals


class MealItemIn(BaseModel):
    id: str | None = None
    food_name: str = Field(max_length=120)
    food_id: str | None = None
    portion_g: float = Field(gt=0, le=5000)
    kcal: float = Field(ge=0, le=10000)
    protein_g: float = Field(default=0, ge=0, le=1000)
    carbs_g: float = Field(default=0, ge=0, le=1000)
    fat_g: float = Field(default=0, ge=0, le=1000)
    confidence: float | None = Field(default=None, ge=0, le=1)
    source: Literal["user_confirmed", "vision_estimate"] = "user_confirmed"


class MealItemOut(MealItemIn, ORMModel):
    meal_id: str


class MealIn(BaseModel):
    id: str | None = None
    logged_at: datetime
    meal_type: Literal["breakfast", "lunch", "dinner", "snack"] = "lunch"
    status: Literal["draft", "confirmed"] = "draft"
    source: Literal["manual", "photo"] = "manual"
    photo_media_id: str | None = None
    notes: str | None = None


class MealOut(ORMModel):
    id: str
    logged_at: datetime
    meal_type: str
    status: str
    source: str
    photo_media_id: str | None
    notes: str | None
    items: list[MealItemOut] = []
    updated_at: datetime
    deleted_at: datetime | None = None


class MealPatch(BaseModel):
    status: Literal["draft", "confirmed"] | None = None
    notes: str | None = None
    meal_type: Literal["breakfast", "lunch", "dinner", "snack"] | None = None
    logged_at: datetime | None = None


class FoodCandidate(BaseModel):
    food_id: str | None
    food_name: str
    portion_options_g: list[float]
    selected_portion_g: float
    kcal: float
    protein_g: float
    carbs_g: float
    fat_g: float
    confidence: float = Field(ge=0, le=1)
    rationale: str


class MealPhotoAnalysis(BaseModel):
    provider: str  # "demo-mock" | "llm:<model>" — demo output is always labeled
    candidates: list[FoodCandidate]
    disclaimer: str
    trace_id: str | None = None


class SuggestionFood(BaseModel):
    name: str
    portion_label: str
    kcal: float


class MealSuggestion(BaseModel):
    title: str
    why: str
    foods: list[SuggestionFood]
    kcal_estimate: float


class SuggestionsOut(BaseModel):
    suggestions: list[MealSuggestion]
    filtered_for_allergies: list[str]
    note: str


# ---------------------------------------------------------------- products


class IngredientFinding(BaseModel):
    name: str
    matched: bool
    category: str = "unknown"
    allergen_group: str | None = None
    is_added_sugar: bool = False
    irritant: bool = False
    note: str | None = None


class ProductAlternative(BaseModel):
    title: str
    why: str


class ProductAnalysis(BaseModel):
    status: Literal["analyzed", "insufficient_data"]
    source: str  # user_entry | openfoodfacts
    analyzed_at: datetime
    product_name: str | None = None
    barcode: str | None = None
    ingredients: list[IngredientFinding] = []
    allergen_hits: list[str] = []
    added_sugars: list[str] = []
    unknown_count: int = 0
    total_ingredients: int = 0
    alternatives: list[ProductAlternative] = []
    data_freshness: str | None = None
    disclaimer: str


class ProductAnalyzeIn(BaseModel):
    barcode: str | None = Field(default=None, max_length=40)
    product_name: str | None = Field(default=None, max_length=160)
    ingredient_text: str | None = Field(default=None, max_length=4000)
    nutrition_text: str | None = Field(default=None, max_length=2000)


class ProductScanIn(BaseModel):
    id: str | None = None
    scanned_at: datetime
    barcode: str | None = None
    product_name: str | None = None
    brand: str | None = None
    source: Literal["user_entry", "openfoodfacts"] = "user_entry"
    status: Literal["analyzed", "insufficient_data"] = "analyzed"
    result: dict = Field(default_factory=dict)
    input_text: str | None = None
    note: str | None = None


class ProductScanOut(ORMModel):
    id: str
    scanned_at: datetime
    barcode: str | None
    product_name: str | None
    brand: str | None
    source: str
    status: str
    result: dict
    input_text: str | None
    note: str | None
    updated_at: datetime
    deleted_at: datetime | None = None


# ---------------------------------------------------------------- skin & hair


class SkinHairEntryIn(BaseModel):
    id: str | None = None
    journal_type: Literal["skin", "hair"]
    captured_at: datetime
    zone: Literal["face", "scalp", "beard", "arm", "back", "other"] = "face"
    photo_media_id: str | None = None
    lighting_note: str | None = Field(default=None, max_length=160)
    angle_note: str | None = Field(default=None, max_length=160)
    notes: str | None = None
    routine_steps: list[str] = []
    concern_tags: list[str] = []


class SkinHairEntryOut(ORMModel):
    id: str
    journal_type: str
    captured_at: datetime
    zone: str
    photo_media_id: str | None
    lighting_note: str | None
    angle_note: str | None
    notes: str | None
    routine_steps: list[str]
    concern_tags: list[str]
    updated_at: datetime
    deleted_at: datetime | None = None


class CompareIn(BaseModel):
    journal_type: Literal["skin", "hair"]
    from_date: datetime | None = None
    to_date: datetime | None = None


class CompareOut(BaseModel):
    summary: str
    entry_count: int
    span_days: int | None
    uncertainty_note: str


# ---------------------------------------------------------------- coach / progress


class Grounding(BaseModel):
    statement: str
    source: Literal["user_data", "general_guidance", "estimate"]


class CoachAction(BaseModel):
    label: str
    target: str  # route name in the app, e.g. "train/active"


class CoachReply(BaseModel):
    text: str
    grounding: list[Grounding] = []
    actions: list[CoachAction] = []
    trace_id: str | None = None


class CoachAskIn(BaseModel):
    text: str = Field(min_length=1, max_length=2000)


class CoachMessageOut(ORMModel):
    id: str
    role: str
    text: str
    grounding: list[dict] = []
    actions: list[dict] = []
    trace_id: str | None
    created_at: datetime


class Citation(BaseModel):
    ref_type: str  # session | meal | skinhair_entry
    ref_id: str
    date: str
    detail: str


class WeeklyMetrics(BaseModel):
    # all computed in deterministic code, never by an LLM
    week_start: str
    sessions_done: int
    sessions_planned: int
    adherence_pct: float
    volume_kg: float
    duration_min: float
    meals_logged_days: int
    avg_kcal_per_day: float | None  # estimate; None when <2 days logged
    photo_entries: int


class WeeklyOut(BaseModel):
    metrics: WeeklyMetrics
    review_text: str
    citations: list[Citation] = []


# ---------------------------------------------------------------- media / export / sync


class MediaUploadIn(BaseModel):
    content_type: Literal["image/jpeg", "image/png", "image/webp"]
    size_bytes: int = Field(gt=0, le=10_485_760)
    purpose: Literal["meal", "skinhair", "product_label", "workout"] = "skinhair"


class MediaUploadOut(BaseModel):
    media_id: str
    upload_url: str
    max_size_bytes: int


class SyncPullOut(BaseModel):
    server_time: datetime
    sessions: list[SessionOut]
    sets: list[SetOut]
    movement_observations: list[MovementObservationOut]
    meals: list[MealOut]
    product_scans: list[ProductScanOut]
    skinhair_entries: list[SkinHairEntryOut]
    coach_messages: list[CoachMessageOut]
    preferences: PreferencesOut | None
    profile: ProfileOut | None
