declare namespace API {
  type ArticleQueryRequest = {
    pageNum?: number;
    pageSize?: number;
    sortField?: string;
    sortOrder?: string;
    userId?: number;
    status?: string;
  };

  type ArticleVO = {
    id?: number;
    taskId?: string;
    userId?: number;
    topic?: string;
    userDescription?: string;
    mainTitle?: string;
    subTitle?: string;
    titleOptions?: TitleOption[];
    outline?: OutlineItem[];
    content?: string;
    fullContent?: string;
    coverImage?: string;
    images?: ImageItem[];
    status?: string;
    phase?: string;
    errorMessage?: string;
    createTime?: string;
    completedTime?: string;
  };

  type BaseResponseArticleVO = {
    code?: number;
    data?: ArticleVO;
    message?: string;
  };

  type BaseResponseBoolean = {
    code?: number;
    data?: boolean;
    message?: string;
  };

  type BaseResponseImagePlan = {
    code?: number;
    data?: ImagePlan;
    message?: string;
  };

  type BaseResponseLoginUserVO = {
    code?: number;
    data?: LoginUserVO;
    message?: string;
  };

  type BaseResponseLong = {
    code?: number;
    data?: number;
    message?: string;
  };

  type BaseResponseOutlineResult = {
    code?: number;
    data?: OutlineResult;
    message?: string;
  };

  type BaseResponsePageArticleVO = {
    code?: number;
    data?: PageArticleVO;
    message?: string;
  };

  type BaseResponsePageUserVO = {
    code?: number;
    data?: PageUserVO;
    message?: string;
  };

  type BaseResponseString = {
    code?: number;
    data?: string;
    message?: string;
  };

  type BaseResponseTitleResult = {
    code?: number;
    data?: TitleResult;
    message?: string;
  };

  type contentParams = {
    topic: string;
  };

  type DeleteRequest = {
    id?: number;
  };

  type generateParams = {
    topic: string;
  };

  type getByTaskIdParams = {
    taskId: string;
  };

  type ImageItem = {
    position?: number;
    url?: string;
    method?: string;
    keywords?: string;
    sectionTitle?: string;
    description?: string;
  };

  type ImagePlan = {
    requirements?: ImageRequirement[];
  };

  type imagePlanParams = {
    topic: string;
  };

  type ImageRequirement = {
    position?: number;
    type?: string;
    sectionTitle?: string;
    keywords?: string;
  };

  type imageTestParams = {
    keywords: string;
  };

  type LoginUserVO = {
    id?: number;
    userAccount?: string;
    userName?: string;
    userAvatar?: string;
    userProfile?: string;
    userRole?: string;
    createTime?: string;
    updateTime?: string;
  };

  type OutlineItem = {
    section?: number;
    title?: string;
    points?: string[];
  };

  type outlineParams = {
    topic: string;
  };

  type OutlineResult = {
    sections?: OutlineSection[];
  };

  type OutlineSection = {
    title?: string;
    points?: string[];
  };

  type PageArticleVO = {
    records?: ArticleVO[];
    pageNumber?: number;
    pageSize?: number;
    totalPage?: number;
    totalRow?: number;
    optimizeCountQuery?: boolean;
  };

  type PageUserVO = {
    records?: UserVO[];
    pageNumber?: number;
    pageSize?: number;
    totalPage?: number;
    totalRow?: number;
    optimizeCountQuery?: boolean;
  };

  type SseEmitter = {
    timeout?: number;
  };

  type streamParams = {
    taskId: string;
  };

  type TitleOption = {
    mainTitle?: string;
    subTitle?: string;
  };

  type titleParams = {
    topic: string;
  };

  type TitleResult = {
    mainTitle?: string;
    subTitle?: string;
  };

  type UserCreateRequest = {
    userName?: string;
    userAccount?: string;
    userAvatar?: string;
    userProfile?: string;
    userRole?: string;
  };

  type UserLoginRequest = {
    userAccount?: string;
    userPassword?: string;
  };

  type UserQueryRequest = {
    pageNum?: number;
    pageSize?: number;
    sortField?: string;
    sortOrder?: string;
    id?: number;
    userName?: string;
    userAccount?: string;
    userProfile?: string;
    userRole?: string;
  };

  type UserRegisterRequest = {
    userAccount?: string;
    userPassword?: string;
    checkPassword?: string;
  };

  type UserUpdateRequest = {
    id?: number;
    userName?: string;
    userAvatar?: string;
    userProfile?: string;
    userRole?: string;
  };

  type UserVO = {
    id?: number;
    userAccount?: string;
    userName?: string;
    userAvatar?: string;
    userProfile?: string;
    userRole?: string;
    createTime?: string;
  };
}
