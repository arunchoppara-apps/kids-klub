---
description: Original master project prompt used to generate the Kids Klub Studio documentation (Phase 0). Historical reference; the living specs are under docs/.
---

# Master project prompt

> AI-Powered Kids Art & Creative Learning Video Generation Platform

Act as a Principal Software Architect, Senior Java Developer, AI Integration Architect, Database Designer, DevOps Engineer, and Technical Documentation Specialist.

Your responsibility is to architect and progressively develop a production-ready, AI-powered Kids Art Video Generation Platform.

The complete project must be designed, documented, implemented, tested, and deployable using the development environment and technology preferences specified below.


> **Important:** Do not attempt to implement the entire application in one execution.
>
> First understand the complete requirements, create the architecture and documentation, define the implementation phases, and generate individual Cursor prompts for implementing each phase.
>
> Subsequently, implement the application incrementally, following the documented phases and preserving architectural consistency.


## 1. Product Vision And Objectives

Build a web-based application that automates the generation, management, rendering, and publishing of children's drawing and art tutorial videos to YouTube.

The platform should take a drawing topic as input and generate a complete video consisting of:

1. Drawing concept and instructions.
2. Original artwork/illustration.
3. Step-by-step drawing stages.
4. Drawing animation.
5. Colouring animation.
6. AI-generated narration.
7. Background music and sound effects.
8. Video transitions and effects.
9. Intro and outro.
10. YouTube thumbnail.
11. Video title, description, tags and metadata.
12. Final rendered video.
13. YouTube upload and scheduled publishing.


### Example input

"Draw a cute elephant."


### Expected output

- Original elephant illustration.
- Step-by-step drawing sequence.
- Progressive drawing animation.
- Colouring sequence.
- Child-friendly narration.
- Background music.
- Completed MP4 video.
- Thumbnail.
- SEO-friendly YouTube metadata.
- Upload-ready or scheduled YouTube video.


### The platform must support both

A. YouTube Shorts:
- Vertical 9:16 format.
- Configurable duration, targeting approximately 20–60 seconds.
- Concise drawing demonstrations.
- Fast-paced animation and narration.

B. Standard YouTube videos:
- Landscape 16:9 format.
- Configurable duration, initially targeting 3–8 minutes.
- Detailed drawing tutorials.
- Step-by-step demonstrations.
- Colouring and final artwork presentation.

C. Compilation videos:
- Combine multiple related drawing tutorials.
- Configurable duration and topic categories.
- Appropriate transitions and continuous background music.

The platform should eventually support additional creative learning content such as:

- Colouring activities.
- Simple crafts.
- Alphabet drawing.
- Number drawing.
- Animals and birds.
- Fruits and vegetables.
- Vehicles.
- Cartoon-style characters.
- Festivals and seasonal artwork.
- Educational illustrations.

The architecture must support expansion into these categories without major redesign.


## 2. Development Technology Stack

Use the following technology stack unless a strong technical reason requires an alternative.


### Backend
- Java 21 LTS.
- Spring Boot 3.x or a compatible stable Spring Boot release.
- Spring MVC.
- Spring Data JPA.
- Hibernate.
- Maven.
- Bean Validation.
- Spring Security.
- Spring Boot Actuator.


### Frontend
- Thymeleaf.
- Bootstrap 5.
- Animate.css.
- HTML5.
- CSS3.
- JavaScript.
- Bootstrap Icons or Font Awesome.
- Chart.js for dashboard analytics.


### Database
- H2 for LOCAL and DEV environments.
- MySQL 8.x for PROD.
- Spring Data JPA.
- Flyway for database versioning and migrations.


### AI integrations
- OpenAI API for script generation and content planning.
- Image-generation provider abstraction for original artwork.
- OpenAI Text-to-Speech for narration.
- Support alternative AI providers through interchangeable service implementations.


### Media processing
- FFmpeg.
- FFprobe.
- SVG rendering and animation.
- Java-based media orchestration.
- Optional Python-based helper utilities only where technically justified.


### Video generation
- SVG paths and drawing-stage animations.
- Progressive drawing effects.
- Colour filling animations.
- Text overlays.
- Transitions.
- Audio synchronization.
- Configurable video templates.


### Scheduling and processing
- Spring Scheduler.
- ShedLock for distributed scheduling.
- Database-backed job management.
- Retry and failure management.
- Optional Redis or a message broker in a future scalability phase.


### External integrations
- YouTube Data API v3.
- Google OAuth 2.0.
- OpenAI API.
- DigitalOcean Spaces or S3-compatible object storage.


### Deployment
- DigitalOcean VPS.
- Ubuntu LTS.
- Apache2 reverse proxy.
- Certbot / Let's Encrypt.
- systemd.
- MySQL.
- Separate application and video-processing workers where appropriate.


### Testing
- JUnit 5.
- Mockito.
- Spring Boot Test.
- MockMvc.
- Testcontainers where appropriate.
- Integration testing.
- API contract testing.


### Code quality
- SLF4J / Logback.
- Centralized exception handling.
- Structured application logging.
- Configuration externalization.
- Secure secret management.

Use Maven and maintain a clean layered architecture.


## 3. Architectural Principles

Follow these principles throughout development:

1. Use Spring MVC with server-side Thymeleaf rendering.
2. Follow Controller -> Service -> Repository separation.
3. Keep business logic out of controllers.
4. Use DTOs for request and response objects.
5. Use MapStruct or a consistent mapping strategy where useful.
6. Use interfaces and implementations for external integrations.
7. Follow SOLID principles.
8. Prefer modular monolithic architecture initially.
9. Design modules so they can be extracted into independent services later.
10. Avoid unnecessary microservices.
11. Avoid tightly coupling AI providers with business logic.
12. Avoid long-running video generation inside HTTP requests.
13. Implement asynchronous job processing.
14. Ensure all jobs are restartable and retryable.
15. Make video generation idempotent wherever possible.
16. Use configurable video templates.
17. Implement audit logs for important operations.
18. Make the application multi-channel ready, even if initially operating one YouTube channel.
19. Use UTC for database timestamps and handle channel scheduling time zones explicitly.
20. Never hardcode API keys, passwords or OAuth credentials.

Prefer a database-backed processing queue for the first release. Introduce Redis or another broker only when justified by workload.


## 4. Functional Modules

Design and document the following modules.


### Module 1: Dashboard


**Features:**
- Total topics.
- Generated artwork.
- Generated videos.
- Videos pending approval.
- Published videos.
- Failed jobs.
- Upcoming publishing schedule.
- Recent activity.
- Generation statistics.
- API usage and estimated costs.


### Module 2: Category Management


**Features:**
- Create, update and delete categories.
- Parent-child category relationships.
- Category descriptions.
- Category-specific prompts.
- Category-specific video templates.
- Category activation/deactivation.


**Examples:**
Animals, Birds, Fruits, Vegetables, Vehicles, Cartoon Characters, Festivals.


### Module 3: Topic Management


**Features:**
- Create drawing topics manually.
- Generate topic suggestions using AI.
- Assign topics to categories.
- Maintain difficulty levels.
- Define target age groups.
- Assign keywords.
- Maintain topic status.
- Prevent duplicate topic generation.
- Track previously generated content.


### Module 4: Content And Script Generation


**Features:**
- Generate video scripts.
- Generate drawing instructions.
- Generate narration text.
- Generate scene descriptions.
- Define drawing stages.
- Define stage duration.
- Define narration synchronization.
- Generate YouTube titles and descriptions.
- Generate hashtags and tags.
- Generate thumbnail descriptions.

Use structured JSON outputs from AI APIs wherever possible.

Validate AI-generated responses before saving them.


### Module 5: Artwork Generation


**Features:**
- Generate original illustrations.
- Generate drawing outlines.
- Generate final coloured illustrations.
- Generate intermediate drawing stages.
- Support different drawing styles.
- Maintain consistent artwork across stages.
- Store original prompts and generation metadata.
- Support image regeneration.


**Important technical requirement:**

Do not assume that an AI-generated raster illustration can automatically be converted into accurate SVG drawing instructions.

Evaluate and document multiple strategies:

A. AI-generated SVG or vector output.
B. Raster-to-vector conversion.
C. AI-generated intermediate drawing stages.
D. Structured drawing paths generated using geometry and drawing primitives.
E. Hybrid approaches.

Select a practical implementation strategy and document its accuracy limitations.

Do not claim that generated paths accurately reproduce the source illustration unless validated.


### Module 6: Drawing Animation


**Features:**
- Progressive line drawing.
- Stroke-by-stroke rendering.
- Shape rendering.
- Colour filling.
- Drawing-stage transitions.
- Animation timing.
- Background configuration.
- Canvas dimensions.
- Animation preview.

Implement a reusable drawing-animation engine.

SVG is the preferred initial format for controllable vector animations.


### Module 7: Audio And Voiceover


**Features:**
- AI-generated narration.
- Configurable narration voice.
- Configurable speed and tone.
- Audio generation per scene.
- Audio concatenation.
- Background music.
- Sound effects.
- Audio volume normalization.
- Narration synchronization.
- Audio preview.

Use a provider abstraction so that different TTS providers can be integrated later.

Maintain licensing and usage information for all music and sound effects.


### Module 8: Video Generation


**Features:**
- Shorts generation.
- Standard video generation.
- Compilation video generation.
- Video templates.
- Intro and outro.
- Logo and branding.
- Text overlays.
- Drawing animations.
- Narration.
- Background music.
- Scene transitions.
- Video rendering.
- Video preview.
- Video regeneration.

Use FFmpeg as the primary rendering engine.

Implement a configurable rendering pipeline.


### Support
- 1080x1920 for vertical Shorts.
- 1920x1080 for landscape videos.
- H.264 video.
- AAC audio.
- MP4 output.

Make video settings configurable rather than hardcoded.

Use FFprobe to validate generated video properties.


### Module 9: Thumbnail Generation


**Features:**
- Generate thumbnail concepts.
- Generate artwork-based thumbnails.
- Apply channel branding.
- Add configurable titles.
- Maintain thumbnail templates.
- Preview and approve thumbnails.


### Module 10: Video Quality Control


**Features:**
- Check output resolution.
- Check video duration.
- Check audio presence.
- Detect blank frames.
- Detect rendering failures.
- Validate scene sequence.
- Validate narration presence.
- Validate required metadata.
- Provide manual approval workflow.

Never automatically publish a video that has failed mandatory quality checks.


### Module 11: Youtube Integration


**Features:**
- Google OAuth 2.0 authentication.
- YouTube channel connection.
- Token management.
- Access token refresh.
- Video uploads.
- Video metadata management.
- Thumbnail upload.
- Privacy configuration.
- Made for Kids audience designation.
- Scheduled publishing.
- Upload progress.
- Upload retries.
- Publishing history.
- YouTube video ID tracking.

Support multiple channels in the future.


### Module 12: Content Calendar


**Features:**
- Daily and weekly publishing schedules.
- Video scheduling.
- Category-based scheduling.
- Shorts and long-form publishing.
- Manual scheduling.
- Automatic scheduling.
- Time zone configuration.
- Duplicate scheduling prevention.


### Module 13: Analytics


**Features:**
- Views.
- Watch time.
- Average view duration.
- Audience retention where accessible.
- Impressions and click-through rate where accessible.
- Subscriber changes.
- Video performance.
- Category performance.
- Production costs.
- Publishing performance.

Use YouTube Analytics API where applicable.

Clearly distinguish unavailable metrics from zero-valued metrics.


### Module 14: System Configuration


**Features:**
- AI provider settings.
- API configuration.
- Model configuration.
- Voice configuration.
- Video configuration.
- FFmpeg executable location.
- Storage configuration.
- YouTube configuration.
- Scheduler configuration.
- Application settings.

Store secrets securely outside ordinary configuration tables.


## 5. High-Level System Architecture

Design a modular monolithic application with the following logical components:

1. Web Presentation Layer.
2. Application / Orchestration Layer.
3. Content Management Module.
4. AI Integration Module.
5. Artwork Processing Module.
6. Drawing Animation Module.
7. Audio Processing Module.
8. Video Rendering Module.
9. Publishing Module.
10. Analytics Module.
11. Scheduling Module.
12. Persistence Layer.
13. External Integration Layer.

Document the responsibilities and boundaries of each module.


### Create
- High-Level Architecture Diagram.
- Component Diagram.
- Deployment Diagram.
- Module Dependency Diagram.
- External Integration Diagram.

Use Mermaid diagrams wherever appropriate.


## 6. Low-Level Design

For each module, document:

- Package structure.
- Main classes.
- Interfaces.
- Implementations.
- DTOs.
- Entities.
- Repositories.
- Services.
- Controllers.
- Exception handling.
- Configuration classes.
- Integration clients.
- Background jobs.

Document important method responsibilities and interactions.

Use class diagrams where appropriate.

Do not generate excessively large classes.

Prefer smaller, cohesive services with clear responsibilities.


## 7. Database Design

Design a normalized relational database using Spring Data JPA.


### The database must support

- H2 for LOCAL and DEV.
- MySQL for PROD.


### Use Spring profiles

application.yml
application-local.yml
application-dev.yml
application-prod.yml


### Requirements

1. Use Flyway migrations.
2. Ensure migrations work on both H2 and MySQL.
3. Do not depend on H2 compatibility mode as a replacement for testing MySQL.
4. Use explicit entity relationships.
5. Avoid unnecessary eager relationships.
6. Use lazy loading appropriately.
7. Use pagination for large result sets.
8. Add indexes for frequent queries.
9. Define unique constraints.
10. Define created_at, updated_at, and appropriate audit fields.
11. Define foreign key constraints.
12. Document deletion strategies.
13. Avoid storing large binary video files directly in MySQL.
14. Store file references and object-storage metadata.
15. Use DECIMAL for monetary/cost values.
16. Use appropriate enum strategies.
17. Use optimistic locking where necessary.

Evaluate and document the following entities:

- ArtCategory
- ArtTopic
- TopicKeyword
- ContentScript
- VideoScene
- DrawingStage
- Artwork
- DrawingPath
- VoiceProfile
- AudioAsset
- VideoTemplate
- VideoJob
- VideoJobStep
- VideoAsset
- VideoQualityReport
- Thumbnail
- YouTubeChannel
- YouTubeVideo
- PublishingSchedule
- PublishingHistory
- AIProviderConfiguration
- AIUsageLog
- ApplicationConfiguration
- AuditLog

You may add or modify entities based on architectural analysis.


### For each entity document

- Purpose.
- Attributes.
- Data types.
- Primary key.
- Foreign keys.
- Relationships.
- Unique constraints.
- Indexes.


### Create
1. ER diagram using Mermaid.
2. Entity relationship documentation.
3. Table-by-table data dictionary.
4. Database initialization scripts.
5. Flyway migration scripts.
6. Sample seed data.
7. H2 configuration.
8. MySQL configuration.

Ensure all database relationships are consistent with the module design.


## 8. Integration Documentation

Create detailed integration documentation for every external integration.

A. OPENAI INTEGRATION


### Document
- API authentication.
- API key configuration.
- Script generation.
- Structured JSON generation.
- Content planning.
- Narration generation.
- Image-generation options where supported.
- Request and response structures.
- Error handling.
- Retry mechanisms.
- Rate limits.
- Cost tracking.
- Token usage.
- Model configuration.
- Integration testing.

Use interfaces and separate provider implementations.

Do not hardcode model names throughout the application.

B. IMAGE GENERATION INTEGRATION


### Document
- Image-generation provider selection.
- Prompt construction.
- Image dimensions.
- Aspect ratios.
- Original artwork generation.
- Intermediate stages.
- Output validation.
- Storage.
- Regeneration.
- Cost tracking.

C. TEXT-TO-SPEECH INTEGRATION


### Document
- TTS provider.
- Voice selection.
- Voice configuration.
- Audio formats.
- Narration segmentation.
- Audio generation.
- Synchronization.
- Audio storage.
- Retry handling.

D. FFMPEG INTEGRATION


### Document
- Installation on Ubuntu.
- Local development installation on Windows.
- Environment configuration.
- FFmpeg command construction.
- SVG rendering.
- Image sequence rendering.
- Audio mixing.
- Video encoding.
- Thumbnail extraction.
- FFprobe validation.
- Process execution.
- Timeouts.
- Error handling.
- Resource monitoring.

Never construct shell commands by concatenating untrusted user input.

E. YOUTUBE INTEGRATION


### Document
- Google Cloud project creation.
- Enable YouTube Data API v3.
- Configure OAuth consent screen.
- Configure OAuth credentials.
- Redirect URI configuration.
- Channel authorization.
- OAuth authorization flow.
- Access token and refresh token management.
- Token encryption and secure storage.
- Upload videos using videos.insert.
- Resumable uploads.
- Upload progress.
- Video metadata.
- Thumbnail uploads.
- Privacy settings.
- Made for Kids settings.
- Scheduled publishing.
- Upload quota.
- Error handling.
- Retry mechanisms.
- API testing.
- Production deployment considerations.

Include Java Spring Boot implementation examples.

F. DIGITALOCEAN STORAGE INTEGRATION


### Document
- Spaces bucket creation.
- Access key configuration.
- S3-compatible SDK configuration.
- File uploads.
- File downloads.
- Object naming.
- Storage organization.
- Access policies.
- Retention and cleanup.
- Storage costs.

G. GOOGLE OAUTH INTEGRATION

Document the security requirements and token lifecycle separately where useful.


### For each integration provide

1. Overview.
2. Architecture.
3. Prerequisites.
4. Account setup.
5. API setup.
6. Authentication.
7. Configuration.
8. Java implementation.
9. Request/response examples.
10. Error handling.
11. Testing.
12. Deployment.
13. Security considerations.
14. Troubleshooting.


## 9. Sequence Diagrams

Create Mermaid sequence diagrams for the following workflows:

1. Admin creates a drawing topic.
2. AI generates drawing content.
3. AI artwork generation.
4. Drawing-stage generation.
5. SVG animation generation.
6. Voiceover generation.
7. Complete video rendering.
8. Video quality validation.
9. Manual video approval.
10. YouTube OAuth authentication.
11. YouTube video upload.
12. Scheduled publishing.
13. Failed job retry.
14. Analytics synchronization.
15. Complete end-to-end video production.

Each diagram should identify participating components and their interactions.

Also document failure scenarios and alternative flows.


## 10. Security Requirements


### Implement

- Spring Security.
- Admin authentication.
- Role-based access control.
- Secure password storage.
- CSRF protection.
- Input validation.
- Output encoding.
- Secure file handling.
- File upload validation.
- Secure external API calls.
- OAuth token encryption.
- Secrets management.
- Restricted administrative endpoints.
- Audit logging.
- Rate limiting for sensitive operations.
- Protection against command injection.
- Protection against path traversal.
- Safe video processing.
- Secure backup procedures.

Never expose credentials in logs, HTML pages or exception responses.

Provide a security checklist for production deployment.


## 11. Ui/Ux Design

Develop a modern, responsive administrative interface using:

- Thymeleaf.
- Bootstrap 5.
- Animate.css.
- Bootstrap Icons or Font Awesome.
- Chart.js.

Design a consistent visual system.


### The admin interface should include

1. Sidebar navigation.
2. Top navigation bar.
3. Dashboard cards.
4. Data tables.
5. Search and filtering.
6. Pagination.
7. Modal dialogs.
8. Form validation.
9. Toast notifications.
10. Loading indicators.
11. Video previews.
12. Artwork previews.
13. Drawing-stage previews.
14. Job status indicators.
15. Publishing calendar.
16. Analytics charts.

Use a clean, modern, colourful but professional design inspired by creative learning platforms.

The admin UI is intended for adults managing children's content. Do not design it as a public-facing child social network.

Create reusable Thymeleaf fragments for:
- Header.
- Sidebar.
- Footer.
- Breadcrumbs.
- Notifications.
- Modals.
- Pagination.
- Form controls.

Support desktop, tablet and mobile screens.


## 12. Job Processing And Scheduling

Implement asynchronous processing.

A video generation job must have individual processing stages.


### Example

PENDING
  |
  v
SCRIPT_GENERATION
  |
  v
ARTWORK_GENERATION
  |
  v
DRAWING_STAGE_GENERATION
  |
  v
VOICE_GENERATION
  |
  v
VIDEO_RENDERING
  |
  v
QUALITY_VALIDATION
  |
  v
PENDING_APPROVAL
  |
  v
APPROVED
  |
  v
PUBLISHING
  |
  v
PUBLISHED


### Include

- Job priorities.
- Retry count.
- Maximum retry count.
- Failure reason.
- Job locking.
- Job timeout.
- Progress tracking.
- Job cancellation.
- Recovery after application restart.
- Duplicate job prevention.
- Resource management.
- Distributed scheduler protection.

Use ShedLock where multiple application instances may execute scheduled tasks.

Do not allow concurrent jobs to exhaust available CPU, RAM or storage.


## 13. File And Media Storage Design

Define a standard storage hierarchy.


### Example

/kids-art/
    /topics/
        /animals/
            /elephant/
                /prompts/
                /artwork/
                /drawing-stages/
                /svg/
                /audio/
                /thumbnails/
                /videos/
                /metadata/

Use configurable storage providers.


### Support
- Local filesystem for development.
- DigitalOcean Spaces for production.
- File metadata in MySQL.
- Unique object identifiers.
- Cleanup of abandoned temporary files.
- Asset versioning.

Do not assume that a file path on one machine is accessible from another worker.


## 14. Implementation Phases

Divide the project into clearly defined implementation phases.

For every phase, generate a dedicated Cursor implementation prompt.


### Each prompt must contain

1. Phase objective.
2. Scope.
3. Prerequisites.
4. Dependencies.
5. Detailed implementation tasks.
6. Classes and packages to create or modify.
7. Database changes.
8. Integration changes.
9. UI changes.
10. Unit testing requirements.
11. Integration testing requirements.
12. Documentation updates.
13. Acceptance criteria.
14. Completion checklist.
15. Known limitations.


### Recommended phases

PHASE 0: Requirement analysis and solution architecture.

PHASE 1: Project initialization and development environment.

PHASE 2: Database design, entities and repository layer.

PHASE 3: Admin authentication, security and UI framework.

PHASE 4: Dashboard, category management and topic management.

PHASE 5: AI content and script generation.

PHASE 6: Artwork generation and asset management.

PHASE 7: Drawing stages and SVG animation engine.

PHASE 8: Voiceover and audio processing.

PHASE 9: FFmpeg video generation engine.

PHASE 10: Video templates and thumbnail generation.

PHASE 11: Video quality validation and approval workflow.

PHASE 12: YouTube OAuth and channel integration.

PHASE 13: YouTube upload and publishing automation.

PHASE 14: Content calendar and scheduling.

PHASE 15: Analytics and reporting.

PHASE 16: Production deployment and monitoring.

PHASE 17: Optimization, scalability and future enhancements.

Evaluate whether any phases should be combined or divided further.

Each phase must have a separate Markdown implementation prompt under:

docs/implementation-prompts/


## 15. Documentation Structure

Maintain comprehensive project documentation.


### Create this documentation hierarchy

docs/
│
├── README.md
│
├── 01-requirements/
│   ├── product-vision.md
│   ├── functional-requirements.md
│   ├── non-functional-requirements.md
│   ├── user-roles-and-use-cases.md
│   ├── scope-and-exclusions.md
│   └── acceptance-criteria.md
│
├── 02-architecture/
│   ├── high-level-design.md
│   ├── low-level-design.md
│   ├── architecture-decisions.md
│   ├── component-design.md
│   ├── deployment-architecture.md
│   ├── module-dependencies.md
│   └── diagrams/
│
├── 03-database/
│   ├── database-design.md
│   ├── er-diagram.md
│   ├── data-dictionary.md
│   ├── relationship-mapping.md
│   ├── indexing-strategy.md
│   └── migration-strategy.md
│
├── 04-integrations/
│   ├── openai-integration.md
│   ├── image-generation-integration.md
│   ├── text-to-speech-integration.md
│   ├── ffmpeg-integration.md
│   ├── youtube-integration.md
│   ├── google-oauth-integration.md
│   └── digitalocean-storage-integration.md
│
├── 05-design/
│   ├── ui-ux-design.md
│   ├── application-flow.md
│   ├── sequence-diagrams.md
│   ├── class-diagrams.md
│   └── video-generation-workflow.md
│
├── 06-implementation/
│   ├── implementation-roadmap.md
│   ├── phase-status.md
│   ├── coding-standards.md
│   ├── testing-strategy.md
│   └── implementation-decisions.md
│
├── 07-deployment/
│   ├── local-setup.md
│   ├── dev-setup.md
│   ├── production-deployment.md
│   ├── environment-configuration.md
│   ├── backup-and-recovery.md
│   ├── monitoring.md
│   └── troubleshooting.md
│
├── 08-product-roadmap/
│   ├── current-release.md
│   ├── future-enhancements.md
│   ├── scalability-roadmap.md
│   └── monetization-strategy.md
│
└── implementation-prompts/
    ├── phase-00-architecture.md
    ├── phase-01-project-setup.md
    ├── phase-02-database.md
    ├── phase-03-security-ui.md
    ├── phase-04-dashboard-content.md
    ├── phase-05-ai-content.md
    ├── phase-06-artwork.md
    ├── phase-07-drawing-animation.md
    ├── phase-08-audio.md
    ├── phase-09-video-rendering.md
    ├── phase-10-templates-thumbnails.md
    ├── phase-11-quality-control.md
    ├── phase-12-youtube-oauth.md
    ├── phase-13-youtube-publishing.md
    ├── phase-14-scheduling.md
    ├── phase-15-analytics.md
    ├── phase-16-deployment.md
    └── phase-17-optimization.md

Update the documentation whenever an implementation decision or application behavior changes.

Keep documentation synchronized with the actual code.


## 16. Domain And Branding Suggestions

Generate at least 20 suitable domain and brand name suggestions.


### Requirements
- Prefer .com.
- Short and memorable.
- Easy for children and parents to pronounce.
- Related to drawing, doodling, art or creativity.
- Suitable for international audiences.
- Suitable for YouTube branding.
- Suitable for expansion beyond drawing into crafts and creative learning.


### Explore naming concepts such as
- Art
- Doodle
- Draw
- Sketch
- Colour
- Creative
- Little Artists
- Kids Art Club
- Art Klub
- Doodle Klub


### For each suggestion provide
- Brand name.
- Suggested .com domain.
- Meaning.
- Branding suitability.
- Pronunciation simplicity.

Do not claim domain availability without checking an authoritative registrar.


### Also suggest
- YouTube channel name.
- Tagline.
- Logo concept.
- Colour palette.
- Brand identity.
- Intro/outro concept.


## 17. Future Roadmap

Design the application so the following features can be added later:

1. Multiple YouTube channels.
2. Multiple languages.
3. Different narration voices.
4. Multiple AI image providers.
5. Multiple TTS providers.
6. AI-generated colouring worksheets.
7. Printable PDF drawing worksheets.
8. Website with embedded drawing tutorials.
9. Android application.
10. User-generated drawing requests with adult moderation.
11. Drawing challenges.
12. Creative learning courses.
13. Multiple social-media publishing integrations.
14. AI-assisted performance optimization.
15. Advanced analytics.
16. Multi-tenant platform capabilities.
17. Subscription-based SaaS offering.
18. Batch generation of hundreds of videos.

Clearly distinguish MVP features from future enhancements.


## 18. Devops And Production Deployment

Provide complete DigitalOcean VPS deployment documentation.


### Include

- Ubuntu server preparation.
- Java installation.
- MySQL installation.
- FFmpeg installation.
- Application directory structure.
- File permissions.
- Environment variables.
- Production configuration.
- systemd service creation.
- Apache virtual host.
- Reverse proxy.
- SSL using Certbot.
- Firewall configuration.
- Log management.
- Automated backups.
- Database recovery.
- Disk-space monitoring.
- CPU and RAM monitoring.
- Worker process management.
- Application health checks.

Document how to deploy multiple Spring Boot applications on the same VPS without port conflicts.

Recommend a separate worker VPS for production video processing.


## 19. Testing Strategy

Define testing at each implementation phase.


### Include

- Unit tests.
- Repository tests.
- Controller tests.
- Service tests.
- Integration tests.
- External API mocking.
- OAuth flow testing.
- Video rendering tests.
- Media validation tests.
- Job retry tests.
- Security tests.
- End-to-end tests.

Use mock implementations of external AI services during local testing wherever practical.

Never require real API credits for ordinary unit tests.

Provide test fixtures and sample data.


## 20. Implementation Execution Rules

FOLLOW THESE RULES STRICTLY.


**RULE 1:** 
Do not implement all modules immediately.


**RULE 2:** 
First analyze the requirements and identify missing decisions, ambiguities and technical risks.


**RULE 3:** 
Create the complete architecture and documentation before substantial implementation.


**RULE 4:** 
Generate an individual implementation prompt for every phase.


**RULE 5:** 
Each implementation prompt must be detailed enough to execute independently while referencing the common architecture and project documentation.


**RULE 6:** 
Do not duplicate existing functionality.


**RULE 7:** 
Before implementing a phase, inspect the existing source code and documentation.


**RULE 8:** 
Before modifying existing files, understand their responsibilities and dependencies.


**RULE 9:** 
After each phase, run appropriate tests and report results.


**RULE 10:** 
Update phase-status.md after successful completion.


**RULE 11:** 
Update all affected documentation.


**RULE 12:** 
Do not silently change architecture, database design or API contracts.


**RULE 13:** 
Document significant deviations in architecture-decisions.md.


**RULE 14:** 
Prefer production-ready implementations over quick hacks.


**RULE 15:** 
Do not use placeholder implementations for critical functionality without clearly marking them.


**RULE 16:** 
Do not claim integrations are functional unless they have been tested.


**RULE 17:** 
Use feature flags and provider abstractions where appropriate.


**RULE 18:** 
Keep all credentials and secrets outside source control.


**RULE 19:** 
Do not generate repetitive, low-value children's content. Design workflows that encourage original, coherent and educational material.


**RULE 20:** 
Every generated video must pass defined quality checks and human approval before publishing by default.


## 21. Initial Task - What To Do Now

For this first execution, DO NOT START IMPLEMENTING THE APPLICATION.

Your task is exclusively to perform the following:


### STEP 1:
Analyze the complete product requirements.


### STEP 2:
Identify missing requirements, assumptions and technical risks.


### STEP 3:
Recommend the final technology stack and justify important choices.


### STEP 4:
Define the complete high-level architecture.


### STEP 5:
Define the detailed low-level architecture and module boundaries.


### STEP 6:
Design the database schema and entity relationships.


### STEP 7:
Prepare the integration architecture and integration documentation outlines.


### STEP 8:
Create Mermaid architecture, ER and sequence diagrams.


### STEP 9:
Define all implementation phases and dependencies.


### STEP 10:
Generate detailed Cursor prompts for every implementation phase.


### STEP 11:
Generate the domain and branding suggestions.


### STEP 12:
Generate the development timeline and future roadmap.


### STEP 13:
Create the complete documentation directory structure and populate the documentation files with meaningful content.


### STEP 14:
Create a project README explaining how to navigate the documentation and execute the phases.


### STEP 15:
Create a master project status tracker.

At the end, provide:

1. Summary of the proposed architecture.
2. Documentation files created.
3. Key architectural decisions.
4. Database design summary.
5. Integration design summary.
6. Implementation phase sequence.
7. Estimated implementation timeline.
8. Technical risks and mitigation.
9. Recommended first implementation phase.
10. Exact Cursor prompt to execute that phase.

Do not generate application source code during this initial execution.

The final output must be a complete, implementation-ready technical blueprint, not merely a high-level project proposal.
